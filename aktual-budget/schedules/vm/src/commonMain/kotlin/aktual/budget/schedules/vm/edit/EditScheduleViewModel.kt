package aktual.budget.schedules.vm.edit

import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.RulesDao
import aktual.budget.db.dao.ScheduleDao
import aktual.budget.model.AccountId
import aktual.budget.model.Condition
import aktual.budget.model.PayeeId
import aktual.budget.model.RuleAction
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.model.upcomingDates
import aktual.budget.schedules.domain.ScheduleStatus
import aktual.budget.schedules.domain.ScheduleTransactionPoster
import aktual.budget.schedules.domain.SchedulesLoader
import aktual.budget.schedules.vm.edit.EditScheduleState.Failure
import aktual.core.utils.Calendar
import aktual.core.utils.finally
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Stable
@AssistedInject
class EditScheduleViewModel
internal constructor(
  @Assisted private val scheduleId: ScheduleId?,
  private val scheduleDao: ScheduleDao,
  private val rulesDao: RulesDao,
  private val payeeDao: PayeeDao,
  private val accountDao: AccountDao,
  private val loader: SchedulesLoader,
  private val writer: ScheduleWriter,
  private val poster: ScheduleTransactionPoster,
  calendar: Calendar,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val openedOn = calendar.today()

  val today: StateFlow<LocalDate> =
    calendar
      .observeToday()
      .stateIn(viewModelScope, WhileSubscribed(stopTimeoutMillis = 5_000), openedOn)

  // What's currently saved, so edits can be compared against it and thrown away
  private val mutableSaved = MutableStateFlow<SavedSchedule?>(null)
  private val mutableEntities = MutableStateFlow<Entities?>(null)
  private val mutableFailure = MutableStateFlow<Failure?>(null)
  private val mutableForm = MutableStateFlow<ScheduleForm?>(null)
  private val mutableIsWorking = MutableStateFlow(false)
  private val mutableError = MutableStateFlow<EditScheduleError?>(null)

  private val mutableEvents =
    MutableSharedFlow<EditScheduleEvent>(
      replay = 0,
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )
  val events: SharedFlow<EditScheduleEvent> = mutableEvents.asSharedFlow()

  // The reason the last save or delete failed, shown in a dialog
  val error: StateFlow<EditScheduleError?> = mutableError.asStateFlow()

  val state: StateFlow<EditScheduleState> =
    viewModelScope.launchMolecule(Immediate) {
      val saved by mutableSaved.collectAsState()
      val entities by mutableEntities.collectAsState()
      val failure by mutableFailure.collectAsState()
      val form by mutableForm.collectAsState()
      val isWorking by mutableIsWorking.collectAsState()
      buildState(saved, entities, failure, form, isWorking)
    }

  init {
    viewModelScope.launch { load() }
  }

  private fun buildState(
    saved: SavedSchedule?,
    entities: Entities?,
    failure: Failure?,
    form: ScheduleForm?,
    isWorking: Boolean,
  ): EditScheduleState {
    if (failure != null) return failure
    if (saved == null || entities == null || form == null) return Loading
    return EditScheduleState.Loaded(
      form = form,
      saved = saved.form,
      isNew = scheduleId == null,
      hasChanges = form != saved.form,
      isWorking = isWorking,
      status = saved.status,
      payeeName = form.payee?.let(entities.payeeNames::get),
      accountName = form.account?.let(entities.accountNames::get),
      payees = entities.payees,
      accounts = entities.accounts,
      upcomingDates =
        if (form.date == saved.form.date) saved.upcoming() else form.date.upcoming(openedOn),
      nextDate = saved.nextDate,
    )
  }

  // Follows the next date rather than today, since posting early moves it on
  private fun SavedSchedule.upcoming(): ImmutableList<LocalDate> {
    if (status == Completed) return persistentListOf()
    if (nextDate == null || nextDate <= openedOn) return form.date.upcoming(openedOn)
    // A date moved after a weekend is later than the occurrence it's for, so it isn't found from
    // there
    return (listOf(nextDate) + form.date.upcoming(from = nextDate))
      .distinct()
      .take(UPCOMING_COUNT)
      .toImmutableList()
  }

  private fun ScheduleDate.upcoming(from: LocalDate): ImmutableList<LocalDate> =
    when (this) {
      is Once -> persistentListOf(date)
      is Recurring -> config.upcomingDates(from, count = UPCOMING_COUNT).toImmutableList()
    }

  private suspend fun load() {
    runSuspendCatching(::loadSchedule).onFailure { e ->
      log.e(e) { "Failed loading schedule $scheduleId" }
      mutableFailure.update { EditScheduleState.OtherFailure(e.requireMessage()) }
    }
  }

  private suspend fun loadSchedule() {
    mutableEntities.update { loadEntities() }
    val saved = loadSaved()
    if (saved == null) {
      mutableFailure.update { NotFound }
    } else {
      mutableSaved.update { saved }
      mutableForm.update { saved.form }
    }
  }

  private suspend fun loadEntities(): Entities {
    val payees =
      payeeDao
        .getAllActive()
        .mapNotNull { row -> row.name?.let { NamedEntity(row.id, it) } }
        .toImmutableList()
    val accounts =
      accountDao
        .getAllActive()
        .mapNotNull { row -> row.name?.let { NamedEntity(row.id, it) } }
        .toImmutableList()

    // Closed accounts aren't offered, but a schedule might still point at one
    val accountNames = accountDao.nameMap().mapNotNull { [id, name] -> name?.let { id to it } }
    return Entities(
      payees = payees,
      accounts = accounts,
      payeeNames = payees.associate { it.id to it.name },
      accountNames = accountNames.toMap(),
    )
  }

  private suspend fun loadSaved(): SavedSchedule? {
    if (scheduleId == null) {
      val form =
        ScheduleForm(
          name = "",
          payee = null,
          account = mutableEntities.value?.accounts?.singleOrNull()?.id,
          amount = ScheduleAmount.Approximately(Zero),
          date = ScheduleDate.Recurring(defaultRecurConfig(start = openedOn)),
          postsTransaction = false,
        )
      return SavedSchedule(
        form,
        ruleId = null,
        conditions = emptyList(),
        actions = emptyList(),
        status = null,
        nextDate = null,
      )
    }

    val row = scheduleDao[scheduleId] ?: return null
    val rule = row.rule?.let { rulesDao[it] }
    val conditions = rule?.conditions ?: row._conditions.orEmpty()
    val form =
      conditions.toForm(
        name = row.name,
        postsTransaction = row.posts_transaction == true,
        mappedPayee = row._payee,
        today = openedOn,
      )
    val schedule = loader.load(scheduleId)
    return SavedSchedule(
      form = form,
      ruleId = row.rule,
      conditions = conditions,
      actions = rule?.actions.orEmpty(),
      status = schedule?.status,
      nextDate = schedule?.takeUnless { it.isCompleted }?.nextDate,
    )
  }

  fun setName(name: String) = updateForm { it.copy(name = name) }

  fun setPayee(payee: PayeeId) = updateForm { it.copy(payee = payee) }

  fun setAccount(account: AccountId) = updateForm { it.copy(account = account) }

  fun setAmount(amount: ScheduleAmount) = updateForm { it.copy(amount = amount) }

  fun setDate(date: ScheduleDate) = updateForm { it.copy(date = date) }

  fun setAmountType(type: ScheduleAmountType) = updateForm {
    it.copy(amount = it.amount.withType(type))
  }

  fun setSkipWeekend(skip: Boolean) = updateForm { form ->
    when (val date = form.date) {
      is Once -> form
      is Recurring -> form.copy(date = ScheduleDate.Recurring(date.config.copy(skipWeekend = skip)))
    }
  }

  fun setPostsTransaction(posts: Boolean) = updateForm { it.copy(postsTransaction = posts) }

  // Throws away unsaved edits
  fun revert() = mutableForm.update { form -> mutableSaved.value?.form ?: form }

  fun dismissError() = mutableError.update { null }

  private fun updateForm(makeCopy: (ScheduleForm) -> ScheduleForm) = mutableForm.update { form ->
    form?.let(makeCopy)
  }

  fun save() {
    val loaded = state.value as? Loaded ?: return
    val saved = mutableSaved.value ?: return
    if (!loaded.canSave) return

    mutableIsWorking.update { true }
    viewModelScope.launch {
      runSuspendCatching { save(loaded.form, saved) }
        .onFailure { e ->
          if (e is DuplicateScheduleNameException) {
            log.w(TAG, e) { "Duplicate name saving $scheduleId" }
            mutableError.update { EditScheduleError.DuplicateName(loaded.form.name.trim()) }
          } else {
            log.e(TAG, e) { "Failed saving $scheduleId" }
            mutableError.update { EditScheduleError.Saving(e.requireMessage()) }
          }
        }
        .finally { mutableIsWorking.update { false } }
    }
  }

  private suspend fun save(form: ScheduleForm, saved: SavedSchedule) {
    if (scheduleId == null) {
      writer.create(form)
      mutableEvents.tryEmit(Created)
    } else {
      val ruleId = saved.ruleId ?: error("Schedule $scheduleId has no rule")
      writer.update(scheduleId, ruleId, saved.conditions, saved.actions, form)
      loadSaved()?.let { reloaded ->
        mutableSaved.update { reloaded }
        mutableForm.update { reloaded.form }
      }
      mutableEvents.tryEmit(Saved)
    }
  }

  fun delete() {
    val id = scheduleId ?: return
    val saved = mutableSaved.value ?: return

    mutableIsWorking.update { true }
    viewModelScope.launch {
      runSuspendCatching {
        writer.delete(id, saved.ruleId)
        mutableEvents.tryEmit(Deleted)
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed deleting $id" }
          mutableError.update { EditScheduleError.Deleting(e.requireMessage()) }
        }
        .finally { mutableIsWorking.update { false } }
    }
  }

  fun post(date: LocalDate) {
    val id = scheduleId ?: return
    val loaded = state.value as? Loaded ?: return
    if (!loaded.canPost) return
    val name = loaded.saved.name.ifBlank { null }

    mutableIsWorking.update { true }
    viewModelScope.launch {
      runSuspendCatching {
        val posted = poster.post(id, date)
        mutableEvents.tryEmit(EditScheduleEvent.Posted(name, posted))
        reload()
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed posting $id" }
          mutableEvents.tryEmit(EditScheduleEvent.PostFailed(name))
        }
        .finally { mutableIsWorking.update { false } }
    }
  }

  fun undoPost(event: EditScheduleEvent.Posted) {
    mutableIsWorking.update { true }
    viewModelScope.launch {
      runSuspendCatching {
        poster.unpost(event.posted)
        reload()
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed undoing post of $scheduleId" }
          mutableEvents.tryEmit(EditScheduleEvent.UnpostFailed(event.name))
        }
        .finally { mutableIsWorking.update { false } }
    }
  }

  // Picks up the new status and dates, leaving any edits alone. Failing here doesn't mean that the
  // change before it failed, so it's only logged
  private suspend fun reload() {
    runSuspendCatching(::loadSaved)
      .onFailure { e -> log.e(TAG, e) { "Failed reloading $scheduleId" } }
      .onSuccess { saved -> if (saved != null) mutableSaved.update { saved } }
  }

  private data class SavedSchedule(
    val form: ScheduleForm,
    val ruleId: RuleId?,
    val conditions: List<Condition>,
    val actions: List<RuleAction>,
    val status: ScheduleStatus?,
    val nextDate: LocalDate?,
  )

  private data class Entities(
    val payees: ImmutableList<NamedEntity<PayeeId>>,
    val accounts: ImmutableList<NamedEntity<AccountId>>,
    val payeeNames: Map<PayeeId, String>,
    val accountNames: Map<AccountId, String>,
  )

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(BudgetScope::class)
  interface Factory : ManualViewModelAssistedFactory {
    fun create(scheduleId: ScheduleId?): EditScheduleViewModel
  }

  private companion object {
    const val TAG = "EditScheduleViewModel"
    const val UPCOMING_COUNT = 5
  }
}
