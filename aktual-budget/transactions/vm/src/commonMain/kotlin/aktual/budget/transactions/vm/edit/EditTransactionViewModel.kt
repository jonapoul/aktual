package aktual.budget.transactions.vm.edit

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.PayeeId
import aktual.budget.model.ScheduleId
import aktual.budget.model.TransactionId
import aktual.budget.payees.domain.NearbyPayee
import aktual.budget.rules.domain.LoadedRules
import aktual.budget.rules.domain.RuleTransaction
import aktual.budget.schedules.domain.Schedule
import aktual.budget.tags.domain.TagLabel
import aktual.budget.transactions.domain.LoadedTransaction
import aktual.budget.transactions.domain.OtherBalances
import aktual.budget.transactions.domain.SplitPart
import aktual.budget.transactions.domain.TransactionDraft
import aktual.budget.transactions.domain.TransactionField
import aktual.budget.transactions.domain.TransactionFields
import aktual.budget.transactions.domain.TransactionLoader
import aktual.budget.transactions.domain.addPart
import aktual.budget.transactions.domain.applyRuleChanges
import aktual.budget.transactions.domain.fillRemaining
import aktual.budget.transactions.domain.isEmpty
import aktual.budget.transactions.domain.rebase
import aktual.budget.transactions.domain.split
import aktual.budget.transactions.domain.splitDifference
import aktual.budget.transactions.domain.transactionDiff
import aktual.budget.transactions.domain.withFields
import aktual.budget.transactions.domain.withPart
import aktual.budget.transactions.domain.withoutPart
import aktual.budget.transactions.vm.edit.EditTransactionState.Failure
import aktual.budget.transactions.vm.toTransaction
import aktual.core.model.Coordinates
import aktual.core.utils.UuidGenerator
import aktual.core.utils.finally
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.core.utils.stateInCatching
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Suppress("TooManyFunctions") // One per editor action
@Stable
@AssistedInject
class EditTransactionViewModel
internal constructor(
  @Assisted private val target: EditTransactionTarget,
  @Assisted private val savedState: SavedStateHandle,
  private val loader: TransactionLoader,
  private val entitiesLoader: EditorEntitiesLoader,
  private val saver: TransactionSaver,
  private val preferences: EditorPreferences,
  private val locations: TransactionLocations,
  private val unusedPayeesFinder: UnusedPayeesFinder,
  private val uuidGenerator: UuidGenerator,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(BudgetScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(
      @Assisted target: EditTransactionTarget,
      @Assisted savedState: SavedStateHandle,
    ): EditTransactionViewModel
  }

  // What's currently saved, following any changes made elsewhere, e.g. by a sync. Stays null for a
  // new transaction
  private val mutableSaved = MutableStateFlow<Saved?>(null)
  private val mutableEntities = MutableStateFlow<EditorEntities?>(null)
  private val mutableFailure = MutableStateFlow<Failure?>(null)
  // The edits in progress. Null for a saved transaction that hasn't been changed, so it follows
  // what's saved
  private val mutableDraft = MutableStateFlow<TransactionDraft?>(null)
  // Payees added by name, or by a rule, which aren't created until the transaction is saved
  private val mutableNewPayees = MutableStateFlow<Map<PayeeId, String>>(emptyMap())
  private val mutableIsWorking = MutableStateFlow(false)
  private val mutableError = MutableStateFlow<EditTransactionError?>(null)
  private val mutableUnusedPayees = MutableStateFlow<UnusedPayees?>(null)
  // Whether a saved transaction has gone, other than by deleting it here
  private val mutableIsGone = MutableStateFlow(false)
  // Whether what's saved changed under the draft in a way that saving it overwrites
  private val mutableHasConflicts = MutableStateFlow(false)
  private var isDeleted = false
  // A draft kept from before the process was killed
  private val restored: EditorSnapshot? = savedState.restoreEditorSnapshot()

  private val syncTransferDate: StateFlow<Boolean> =
    preferences.observeSyncTransferDate().stateInCatching(viewModelScope, false) { e ->
      log.w(e) { "Failed loading sync-transfer-date" }
    }

  private val isPickingCategory = MutableStateFlow(false)

  // The category balances of the month the transaction's in, only worked out while the category
  // picker's open
  private val categoryBalances: StateFlow<MonthBalances> =
    combine(mutableDraft, mutableSaved, isPickingCategory) { draft, saved, isPicking ->
        (draft ?: saved?.draft)?.month() to isPicking
      }
      .distinctUntilChanged()
      .flatMapLatest { [month, isPicking] ->
        if (isPicking) {
          entitiesLoader.observeBalances(month)
        } else {
          emptyFlow()
        }
      }
      .stateIn(viewModelScope, Eagerly, MonthBalances(month = null, balances = emptyMap()))

  // The account's balances without the transaction, where its draft puts it. Worked out again when
  // the draft moves to another account or date
  private val otherBalances: StateFlow<BalancesAt?> =
    combine(mutableDraft, mutableSaved) { draft, saved ->
        (draft ?: saved?.draft)?.let { position(it, saved) }
      }
      .distinctUntilChanged()
      .flatMapLatest { position ->
        position?.let { pos ->
          loader.observeBalances(pos.id, pos.account, pos.date).map { balances ->
            BalancesAt(pos, balances)
          }
        } ?: flowOf(null)
      }
      .stateInCatching(viewModelScope, null) { e ->
        log.w(e) { "Failed loading balances of $target" }
      }

  // Followed, so a tag created from the notes is offered straight away
  private val tags: StateFlow<ImmutableList<TagLabel>> =
    entitiesLoader.observeTags().stateInCatching(viewModelScope, persistentListOf()) { e ->
      log.w(e) { "Failed loading tags" }
    }

  // Followed, so the schedule row can name the one it's linked to
  private val schedules: StateFlow<ImmutableList<Schedule>> =
    entitiesLoader.observeSchedules().stateInCatching(viewModelScope, persistentListOf()) { e ->
      log.w(e) { "Failed loading schedules" }
    }

  private var rules: LoadedRules? = null
  // What a new transaction started as
  private var initial: TransactionDraft? = null
  // What a restored draft of a saved transaction was based on, until it's loaded again
  private var restoredBase: TransactionDraft? = null
  // Fields of a new transaction that the user emptied, which rules mustn't fill back in. As
  // upstream's clearedFields
  private var emptied = emptySet<TransactionField>()
  private var hasUncommittedAmount = false

  private val mutableEvents =
    MutableSharedFlow<EditTransactionEvent>(
      replay = 0,
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )
  val events: SharedFlow<EditTransactionEvent> = mutableEvents.asSharedFlow()

  private val mutableLocation = MutableStateFlow(LocationSearch())

  val needsLocationPermission: Boolean
    get() = !locations.hasPermission()

  // Fetched as soon as a new transaction opens, so it's usually ready by the time it's saved
  private val autoLocation: Deferred<Coordinates?>? =
    if (target is New) locations.startAutoLocation() else null

  // Set once the saved transaction's payee takes over the location, so closing doesn't cancel it
  private var isAutoLocationClaimed = false

  // The reason the last save or delete failed, shown in a dialog
  val error: StateFlow<EditTransactionError?> = mutableError.asStateFlow()

  // Set once a save leaves payees unused, until the user picks whether to merge them
  val unusedPayees: StateFlow<UnusedPayees?> = mutableUnusedPayees.asStateFlow()

  val state: StateFlow<EditTransactionState> =
    viewModelScope.launchMolecule(Immediate) {
      val saved by mutableSaved.collectAsState()
      val entities by mutableEntities.collectAsState()
      val failure by mutableFailure.collectAsState()
      val draft by mutableDraft.collectAsState()
      val newPayees by mutableNewPayees.collectAsState()
      val isWorking by mutableIsWorking.collectAsState()
      val tagOptions by tags.collectAsState()
      val isGone by mutableIsGone.collectAsState()
      val hasConflicts by mutableHasConflicts.collectAsState()
      val showHidden by preferences.showHiddenCategories.collectAsState()
      val balances by categoryBalances.collectAsState()
      val scheduleOptions by schedules.collectAsState()
      val location by mutableLocation.collectAsState()
      val syncDates by syncTransferDate.collectAsState()
      val others by otherBalances.collectAsState()
      val changedElsewhere =
        when {
          isGone -> ChangedElsewhere.Deleted
          hasConflicts -> ChangedElsewhere.Conflicting
          else -> null
        }
      buildState(
        saved = saved,
        entities = entities,
        failure = failure,
        draft = draft,
        newPayees = newPayees,
        tags = tagOptions,
        schedules = scheduleOptions,
        categories = CategoryView(showHidden, balances.of((draft ?: saved?.draft)?.month())),
        isWorking = isWorking,
        changedElsewhere = changedElsewhere,
        location = location,
        syncTransferDate = syncDates,
        otherBalances = others,
      )
    }

  init {
    savedState.provideEditorSnapshot(::snapshot)
    viewModelScope.launch { observe() }
  }

  private fun snapshot() =
    EditorSnapshot(
      draft = mutableDraft.value?.toSnapshot(),
      base = (initial ?: mutableSaved.value?.draft ?: restoredBase)?.toSnapshot(),
      newPayees = mutableNewPayees.value.map { [id, name] -> NewPayeeSnapshot(id, name) },
      emptied = emptied,
      hasConflicts = mutableHasConflicts.value,
      hasUncommittedAmount = hasUncommittedAmount,
    )

  @Suppress("LongParameterList") // One per state input
  private fun buildState(
    saved: Saved?,
    entities: EditorEntities?,
    failure: Failure?,
    draft: TransactionDraft?,
    newPayees: Map<PayeeId, String>,
    tags: ImmutableList<TagLabel>,
    schedules: ImmutableList<Schedule>,
    categories: CategoryView,
    isWorking: Boolean,
    changedElsewhere: ChangedElsewhere?,
    location: LocationSearch,
    syncTransferDate: Boolean,
    otherBalances: BalancesAt?,
  ): EditTransactionState {
    if (failure != null) return failure
    // A draft stays open when its transaction's deleted elsewhere, so it isn't lost
    if (changedElsewhere == Deleted && draft == null) return NotFound
    if (entities == null) return Loading
    val form =
      (draft ?: saved?.draft)?.let { current ->
        form(
          draft = current,
          entities = entities,
          newPayees = newPayees,
          tags = tags,
          schedules = schedules,
          categories = categories,
          saved = saved,
          location = location,
          syncTransferDate = syncTransferDate,
          otherBalances = otherBalances,
        )
      }
    return when (target) {
      is Existing -> existingState(saved, form, isWorking, changedElsewhere)
      is New -> newState(entities, form, isWorking)
    }
  }

  private fun existingState(
    saved: Saved?,
    form: TransactionForm?,
    isWorking: Boolean,
    changedElsewhere: ChangedElsewhere?,
  ): EditTransactionState {
    if (saved == null || form == null) return Loading
    return EditTransactionState.Loaded(
      saved = saved.details,
      mode = TransactionEditMode.Edit(form),
      isWorking = isWorking,
      changedElsewhere = changedElsewhere,
    )
  }

  private fun newState(
    entities: EditorEntities,
    form: TransactionForm?,
    isWorking: Boolean,
  ): EditTransactionState =
    when {
      entities.options.accounts.isEmpty() -> NoAccounts
      entities.options.categoryGroups.all { it.categories.isEmpty() } -> NoCategories
      form == null -> Loading
      else ->
        EditTransactionState.Loaded(
          saved = null,
          mode = TransactionEditMode.Create(form),
          isWorking = isWorking,
        )
    }

  // A name the pickers don't offer, like a closed account's, falls back to the saved one
  @Suppress("LongParameterList") // One per state input
  private fun form(
    draft: TransactionDraft,
    entities: EditorEntities,
    newPayees: Map<PayeeId, String>,
    tags: ImmutableList<TagLabel>,
    schedules: ImmutableList<Schedule>,
    categories: CategoryView,
    saved: Saved?,
    location: LocationSearch,
    syncTransferDate: Boolean,
    otherBalances: BalancesAt?,
  ): TransactionForm {
    val fields = draft.fields
    val transaction = saved?.details?.transaction
    val parts = partForms(draft, entities, newPayees, saved)
    val payeeName =
      fields.payee?.let { id ->
        entities.payeeNames[id]
          ?: newPayees[id]
          ?: transaction?.payee.takeIf { id == saved?.fields?.payee }
      }
    return TransactionForm(
      draft = fields,
      // A split with no payee of its own shows the most common one of its parts, as when viewing
      payeeName = payeeName ?: parts.mostCommonPayee(),
      categoryName =
        fields.category?.let { id ->
          entities.categoryNames[id]
            ?: transaction?.category.takeIf { id == saved?.fields?.category }
        },
      accountName = fields.account?.let(entities.accountNames::get),
      schedule = fields.schedule?.let { id -> schedules.firstOrNull { it.id == id } },
      isOffBudget = fields.account in entities.offBudget,
      isTransfer = entities.isBudgetTransfer(fields.account, fields.payee),
      hasChanges =
        if (saved == null) {
          draft != initial
        } else {
          transactionDiff(saved.details.transaction.id, saved.draft, draft) != null
        },
      options =
        entities.options
          .withoutTransfersTo(fields.account, entities)
          .withCategories(categories)
          .withSchedules(schedules, fields.schedule)
          .copy(tags = tags, nearbyPayees = location.nearby.toOptions(entities)),
      parts = parts,
      splitRemaining = draft.splitDifference,
      locationAction = locationAction(fields.payee, entities),
      isLocating = location.isWorking,
      syncTransferDate = syncTransferDate.takeIf { saved != null && draft.hasTransfer(entities) },
      balances = balances(draft, saved, otherBalances),
      amountChange = saved?.let { fields.amount - it.fields.amount },
    )
  }

  // Falls back to the saved balance while the draft's account and date are the saved ones, so it
  // shows before the first query's back
  private fun balances(
    draft: TransactionDraft,
    saved: Saved?,
    others: BalancesAt?,
  ): TransactionBalances? {
    val position = position(draft, saved) ?: return null
    val amount = draft.fields.amount
    if (others != null && others.position == position) {
      val [before, today] = others.balances
      return TransactionBalances(
        before = before,
        after = before + amount,
        today = today?.takeIf { it != before }?.plus(amount),
      )
    }
    if (saved == null || position != position(saved.draft, saved)) return null
    val before = saved.details.transaction.balance?.minus(saved.fields.amount) ?: return null
    return TransactionBalances(before = before, after = before + amount)
  }

  // Null until a saved transaction's loaded, even if its draft's been restored
  private fun position(draft: TransactionDraft, saved: Saved?): BalancePosition? {
    if (target is Existing && saved == null) return null
    val account = draft.fields.account ?: return null
    return BalancePosition(saved?.details?.transaction?.id, account, draft.fields.date)
  }

  private fun TransactionDraft.hasTransfer(entities: EditorEntities): Boolean =
    fields.payee in entities.transferAccounts || parts.any { it.payee in entities.transferAccounts }

  // A payee that's not created yet, or a transfer, has nowhere to save a location against
  private fun locationAction(payee: PayeeId?, entities: EditorEntities): LocationAction? =
    when {
      !locations.isSupported -> null
      payee == null -> FindNearby
      payee in entities.payeeNames && payee !in entities.transferAccounts -> Save
      else -> null
    }

  private fun List<NearbyPayee>.toOptions(entities: EditorEntities) = mapNotNull { nearby ->
    if (nearby.payee in entities.transferAccounts) return@mapNotNull null
    val name = entities.payeeNames[nearby.payee] ?: return@mapNotNull null
    NearbyPayeeOption(nearby.payee, name, nearby.distance)
  }
    .toImmutableList()

  private fun partForms(
    draft: TransactionDraft,
    entities: EditorEntities,
    newPayees: Map<PayeeId, String>,
    saved: Saved?,
  ): ImmutableList<SplitPartForm> {
    val savedParts = saved?.draft?.parts.orEmpty().associateBy { it.id }
    val savedChildren = saved?.details?.transaction?.children.orEmpty().associateBy { it.id }
    return draft.parts
      .map { part ->
        val old = savedParts[part.id]
        val child = savedChildren[part.id]
        SplitPartForm(
          part = part,
          payeeName =
            part.payee?.let { id ->
              entities.payeeNames[id] ?: newPayees[id] ?: child?.payee.takeIf { id == old?.payee }
            },
          categoryName =
            part.category?.let { id ->
              entities.categoryNames[id] ?: child?.category.takeIf { id == old?.category }
            },
          isTransfer = entities.isBudgetTransfer(draft.fields.account, part.payee),
        )
      }
      .toImmutableList()
  }

  private fun List<SplitPartForm>.mostCommonPayee(): String? = mapNotNull {
    it.payeeName
  }
    .groupingBy { it }
    .eachCount()
    .maxByOrNull { it.value }
    ?.key

  private suspend fun observe() {
    runSuspendCatching(::load).onFailure { e ->
      log.e(e) { "Failed loading $target" }
      mutableFailure.update { EditTransactionState.OtherFailure(e.requireMessage()) }
    }
  }

  private suspend fun load() {
    val entities = entitiesLoader.load()
    mutableEntities.update { entities }
    when (target) {
      is New -> startDraft(target, entities)
      is Existing -> follow(target)
    }
  }

  private suspend fun startDraft(target: EditTransactionTarget.New, entities: EditorEntities) {
    rules = entitiesLoader.loadRules()
    val snapshot = restored
    val restoredDraft = snapshot?.draft
    if (restoredDraft != null) {
      restoreDraft()
      initial = (snapshot.base ?: restoredDraft).toDraft()
      emptied = snapshot.emptied
      return
    }
    val draft = TransactionDraft(entitiesLoader.newFields(target, entities))
    initial = draft
    mutableDraft.update { draft }
  }

  private fun restoreDraft() {
    val snapshot = restored ?: return
    mutableDraft.update { snapshot.draft?.toDraft() }
    mutableNewPayees.update { snapshot.newPayees.associate { payee -> payee.id to payee.name } }
    mutableHasConflicts.update { snapshot.hasConflicts }
    hasUncommittedAmount = snapshot.hasUncommittedAmount
  }

  private suspend fun follow(target: EditTransactionTarget.Existing) {
    val snapshot = restored
    if (snapshot?.draft != null) {
      restoreDraft()
      restoredBase = snapshot.base?.toDraft()
    }
    viewModelScope.launch { loadPayeeLookup() }
    loader.observe(target.id).collect { loaded ->
      if (loaded != null) {
        val saved = loaded.toSaved()
        // What the draft's own save writes, like a new payee's ID, isn't a change made elsewhere
        if (!mutableIsWorking.value) rebaseDraft(onto = saved)
        mutableSaved.update { saved }
        mutableIsGone.update { false }
      } else if (!isDeleted) {
        mutableIsGone.update { true }
      }
    }
  }

  // Moves an open draft onto what's now saved, so it only changes what the user has changed
  private fun rebaseDraft(onto: Saved) {
    val draft = mutableDraft.value ?: return
    val base = mutableSaved.value?.draft ?: restoredBase ?: return
    if (base == onto.draft) return
    val rebased = rebase(base, onto.draft, draft)
    if (rebased.hasConflicts) mutableHasConflicts.update { true }
    mutableDraft.update { rebased.draft }
  }

  // A saved transaction only uses the rules' payees, to add one by name, so it's viewed and
  // edited without them if they fail to load
  private suspend fun loadPayeeLookup() {
    runSuspendCatching { rules = entitiesLoader.loadRules() }
      .onFailure { e -> log.w(e) { "Failed loading rules for $target" } }
  }

  // Throws away any edits and closes, unless they're being saved
  fun discard() {
    if (mutableIsWorking.value) return
    if (target is Existing) closeDraft()
    mutableEvents.tryEmit(Discarded)
  }

  // Puts a saved transaction back to what's saved, staying on it
  fun revert() {
    if (mutableIsWorking.value || target !is Existing) return
    closeDraft()
  }

  private fun closeDraft() {
    mutableDraft.update { null }
    mutableHasConflicts.update { false }
  }

  private fun currentDraft(): TransactionDraft? = mutableDraft.value ?: mutableSaved.value?.draft

  // The amount changes with every key typed, so rules wait for commitAmount()
  fun setAmount(amount: Amount) {
    hasUncommittedAmount = true
    updateDraft(field = null) { it.copy(amount = amount) }
  }

  fun commitAmount() {
    if (!hasUncommittedAmount) return
    hasUncommittedAmount = false
    updateDraft(TransactionField.Amount) { it }
  }

  fun findNearbyPayees() = locate { coordinates ->
    val entities = mutableEntities.value ?: return@locate
    val nearby = locations.nearby(coordinates)
    mutableLocation.update { it.copy(nearby = nearby) }
    val found = nearby.toOptions(entities).isNotEmpty()
    mutableEvents.tryEmit(if (found) NearbyPayeesFound else NoNearbyPayees)
  }

  fun saveLocation() {
    val payee = currentDraft()?.fields?.payee ?: return
    val name = mutableEntities.value?.payeeNames?.get(payee) ?: return
    locate { coordinates ->
      runSuspendCatching {
        val saved = locations.save(payee, coordinates)
        val event =
          if (saved) {
            EditTransactionEvent.LocationSaved(name)
          } else {
            EditTransactionEvent.LocationAlreadySaved(name)
          }
        mutableEvents.tryEmit(event)
      }
        .onFailure { e ->
          log.w(e) { "Failed saving location of $payee" }
          mutableEvents.tryEmit(LocationSaveFailed)
        }
    }
  }

  private fun locate(action: suspend (Coordinates) -> Unit) {
    if (mutableLocation.value.isWorking) return
    mutableLocation.update { it.copy(isWorking = true) }
    viewModelScope.launch {
      runSuspendCatching {
        val coordinates = locations.currentLocation()
        if (coordinates == null) mutableEvents.tryEmit(LocationUnavailable) else action(coordinates)
      }
        .onFailure { e ->
          log.w(TAG, e) { "Failed using location" }
          mutableEvents.tryEmit(LocationUnavailable)
        }
        .finally { mutableLocation.update { it.copy(isWorking = false) } }
    }
  }

  fun setPayee(payee: PayeeId?) = updateDraft(Payee) { it.copy(payee = payee) }

  // Picks the payee with this name, ignoring case, or a new one if there's none
  fun createPayee(name: String) {
    setPayee(resolvePayee(name) ?: return)
  }

  private fun resolvePayee(name: String): PayeeId? {
    val rules = rules ?: return null
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return null
    val id = rules.resolvePayee(trimmed)
    mutableNewPayees.update { it + rules.createdPayees }
    return id
  }

  fun setCategory(category: CategoryId?) = updateDraft(Category) { it.copy(category = category) }

  // An account can't transfer to itself, so moving into the one a payee stands for drops that
  // payee, from the parts of a split too
  fun setAccount(account: AccountId) {
    val transfers = mutableEntities.value?.transferAccounts.orEmpty()
    fun PayeeId?.unlessToAccount() = this?.takeIf { transfers[it] != account }
    updateDraft(Account) { it.copy(account = account, payee = it.payee.unlessToAccount()) }
    updateSplit { draft ->
      draft.copy(parts = draft.parts.map { it.copy(payee = it.payee.unlessToAccount()) })
    }
  }

  fun setDate(date: LocalDate) = updateDraft(Date) { it.copy(date = date) }

  fun setSyncTransferDate(enabled: Boolean) {
    viewModelScope.launch {
      runSuspendCatching { preferences.setSyncTransferDate(enabled) }
        .onFailure { e -> log.e(TAG, e) { "Failed saving sync-transfer-date" } }
    }
  }

  fun setNotes(notes: String) = updateDraft(Notes) { it.copy(notes = notes) }

  fun setCleared(cleared: Boolean) = updateDraft(Cleared) { it.copy(cleared = cleared) }

  // Null unlinks it. As upstream's onLinkSchedule, rules aren't run for it
  fun setSchedule(schedule: ScheduleId?) =
    updateDraft(field = null) { it.copy(schedule = schedule) }

  // As upstream's onUnlockReconciledInner, which leaves it cleared
  fun unlockReconciled() = updateDraft(field = null) { it.copy(reconciled = false) }

  // As upstream's mobile editor, which splits into two empty parts
  fun split() = updateSplit { it.split(::newPartId, count = 2) }

  fun addSplit() = updateSplit { it.addPart(::newPartId) }

  // Removing the last part leaves an ordinary transaction
  fun removeSplit(id: TransactionId) = updateSplit { it.withoutPart(id) }

  fun fillRemaining(id: TransactionId) = updateSplit { it.fillRemaining(id) }

  fun setPartAmount(id: TransactionId, amount: Amount) = updatePart(id) { it.copy(amount = amount) }

  fun setPartPayee(id: TransactionId, payee: PayeeId?) = updatePart(id) { it.copy(payee = payee) }

  fun createPartPayee(id: TransactionId, name: String) {
    setPartPayee(id, resolvePayee(name) ?: return)
  }

  fun setPartCategory(id: TransactionId, category: CategoryId?) =
    updatePart(id) { it.copy(category = category) }

  fun setPartNotes(id: TransactionId, notes: String) = updatePart(id) { it.copy(notes = notes) }

  fun createTag(tag: String) {
    viewModelScope.launch {
      runSuspendCatching { saver.createTag(tag) }
        .onFailure { e ->
          log.e(TAG, e) { "Failed creating tag $tag" }
          mutableError.update { EditTransactionError.CreatingTag(e.requireMessage()) }
        }
    }
  }

  fun dismissError() = mutableError.update { null }

  fun setPickingCategory(isPicking: Boolean) = isPickingCategory.update { isPicking }

  fun toggleHiddenCategories() = preferences.toggleHiddenCategories()

  private fun newPartId(): TransactionId = uuidGenerator(::TransactionId)

  // Rules aren't run on a split's parts
  private fun updateSplit(change: (TransactionDraft) -> TransactionDraft) {
    if (mutableIsWorking.value) return
    val draft = change(currentDraft() ?: return)
    mutableDraft.update { draft }
  }

  private fun updatePart(id: TransactionId, change: (SplitPart) -> SplitPart) =
    updateSplit { draft ->
      val part = draft.parts.firstOrNull { it.id == id }
      if (part == null) draft else draft.withPart(change(part))
    }

  // Setting a field of a new transaction runs the rules on it. Null leaves them out
  private fun updateDraft(
    field: TransactionField?,
    makeCopy: (TransactionFields) -> TransactionFields,
  ) {
    if (mutableIsWorking.value) return
    val current = currentDraft() ?: return
    val updated = current.withFields(makeCopy(current.fields))
    val runsRules = field != null && target is New
    val draft = if (runsRules) withRules(updated, field) else updated
    mutableDraft.update { draft }
  }

  // As onUpdate() in upstream's TransactionEdit.tsx, which only runs rules on new transactions. A
  // rule that splits the transaction gives it its parts, unless it has some already
  private fun withRules(draft: TransactionDraft, updated: TransactionField): TransactionDraft {
    val rules = rules ?: return draft
    val fields = draft.fields
    emptied = if (fields.isEmpty(updated)) emptied + updated else emptied - updated
    val result = rules.run(fields.toRuleTransaction())
    mutableNewPayees.update { it + rules.createdPayees }
    val afterRules = fields.afterRules(result, keepPayee = draft.isSplit)
    val applied = applyRuleChanges(fields, afterRules, updated, emptied)
    return when {
      draft.isSplit -> draft.withFields(applied)
      result.isParent -> TransactionDraft(applied, result.subtransactions.toParts())
      else -> draft.copy(fields = applied)
    }
  }

  private fun List<RuleTransaction>.toParts(): List<SplitPart> = mapIndexed { index, child ->
    SplitPart(
      id = newPartId(),
      amount = child.amount,
      payee = child.payee,
      category = child.category,
      notes = child.notes,
      sortOrder = -(index + 1L),
    )
  }

  fun save() {
    if (mutableIsWorking.value) return
    commitAmount()
    val draft = mutableDraft.value ?: return
    if (draft.splitDifference != null) return
    when (target) {
      is Existing -> saveEdits(target, draft)
      is New -> saveNew(draft)
    }
  }

  private fun saveEdits(target: EditTransactionTarget.Existing, draft: TransactionDraft) {
    val saved = mutableSaved.value ?: return
    if (mutableIsGone.value) return
    val id = saved.details.transaction.id
    if (transactionDiff(id, saved.draft, draft) == null) {
      closeDraft()
      mutableEvents.tryEmit(EditTransactionEvent.Saved)
      return
    }

    // As upstream, only a date edit moves the other side, not one made before the pref was set
    val syncDates = syncTransferDate.value && draft.fields.date != saved.draft.fields.date
    launchSave {
      val written = saver.saveEdits(id, saved.draft, draft, mutableNewPayees.value, syncDates)
      loader.load(target.id)?.let { reloaded -> mutableSaved.update { reloaded.toSaved() } }
      closeDraft()
      val transfers = mutableEntities.value?.transferAccounts.orEmpty()
      val unused = unusedPayeesFinder.find(before = saved.draft, after = written, transfers)
      if (unused == null) {
        mutableEvents.tryEmit(EditTransactionEvent.Saved)
      } else {
        mutableUnusedPayees.update { unused }
      }
    }
  }

  fun mergeUnusedPayees(addRenameRule: Boolean) {
    val unused = mutableUnusedPayees.value ?: return
    if (mutableIsWorking.value) return
    mutableIsWorking.update { true }
    viewModelScope.launch {
      runSuspendCatching {
        val event = unusedPayeesFinder.merge(unused, addRenameRule)
        mutableUnusedPayees.update { null }
        mutableEvents.tryEmit(event)
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed merging unused payees into ${unused.target.id}" }
          mutableUnusedPayees.update { null }
          mutableEvents.tryEmit(MergePayeesFailed)
        }
        .finally { mutableIsWorking.update { false } }
    }
  }

  // The undo snackbar outlives the screen, so this can't be tied to viewModelScope
  fun undoMerge(event: EditTransactionEvent.MergedPayees) = unusedPayeesFinder.undo(event)

  fun keepUnusedPayees() {
    if (mutableUnusedPayees.value == null) return
    mutableUnusedPayees.update { null }
    mutableEvents.tryEmit(EditTransactionEvent.Saved)
  }

  private fun saveNew(draft: TransactionDraft) {
    val account = draft.fields.account ?: return
    launchSave {
      val payee = saver.saveNew(account, draft, mutableNewPayees.value)
      autoSaveLocation(payee)
      mutableEvents.tryEmit(EditTransactionEvent.Saved)
    }
  }

  private fun autoSaveLocation(payee: PayeeId?) {
    val location = autoLocation ?: return
    val transfers = mutableEntities.value?.transferAccounts.orEmpty()
    if (payee == null || payee in transfers) return
    isAutoLocationClaimed = true
    locations.autoSave(location, payee)
  }

  override fun onCleared() {
    if (!isAutoLocationClaimed) autoLocation?.cancel()
  }

  private fun launchSave(save: suspend () -> Unit) {
    mutableIsWorking.update { true }
    viewModelScope.launch {
      runSuspendCatching(save)
        .onFailure { e ->
          log.e(TAG, e) { "Failed saving $target" }
          mutableError.update { EditTransactionError.Saving(e.requireMessage()) }
        }
        .finally { mutableIsWorking.update { false } }
    }
  }

  fun delete() {
    val saved = mutableSaved.value ?: return
    if (mutableIsWorking.value || mutableIsGone.value) return

    mutableIsWorking.update { true }
    viewModelScope.launch {
      runSuspendCatching {
        isDeleted = true
        saver.delete(saved.details.transaction.id)
        mutableEvents.tryEmit(Deleted)
      }
        .onFailure { e ->
          isDeleted = false
          log.e(TAG, e) { "Failed deleting $target" }
          mutableError.update { EditTransactionError.Deleting(e.requireMessage()) }
        }
        .finally { mutableIsWorking.update { false } }
    }
  }

  private fun LoadedTransaction.toSaved(): Saved {
    val transaction = detail.row.toTransaction(balance = Amount(balanceAfter), children = children)
    return Saved(
      details =
        TransactionDetails(
          transaction = transaction,
          cleared = detail.cleared,
          reconciled = detail.reconciled,
          hasReconciledTransfer = hasReconciledTransfer,
        ),
      draft = draft,
    )
  }

  private data class Saved(val details: TransactionDetails, val draft: TransactionDraft) {
    val fields: TransactionFields
      get() = draft.fields
  }

  // Where a transaction would sit among its account's. A new one has no ID
  private data class BalancePosition(
    val id: TransactionId?,
    val account: AccountId,
    val date: LocalDate,
  )

  private data class BalancesAt(val position: BalancePosition, val balances: OtherBalances)

  private companion object {
    const val TAG = "EditTransactionViewModel"
  }
}

// Where the user last looked for nearby payees
private data class LocationSearch(
  val isWorking: Boolean = false,
  val nearby: List<NearbyPayee> = emptyList(),
)
