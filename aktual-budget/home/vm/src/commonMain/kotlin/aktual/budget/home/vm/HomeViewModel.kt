package aktual.budget.home.vm

import aktual.budget.model.AccountId
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.model.DbMetadataKey.Companion.HomeCardOrder
import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.pinned.PinnedReport
import aktual.budget.reports.vm.pinned.PinnedReports
import aktual.budget.reports.vm.pinned.PinnedReports.Companion.MAX_PINNED_REPORTS
import aktual.budget.reports.vm.pinned.ReportPage
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.model.BudgetServer
import aktual.core.model.unaryPlus
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class HomeViewModel
internal constructor(
  private val localPreferences: BudgetLocalPreferences,
  thisMonthLoader: ThisMonthLoader,
  needsAttentionLoader: NeedsAttentionLoader,
  accountsSummaryLoader: AccountsSummaryLoader,
  upcomingSchedulesLoader: UpcomingSchedulesLoader,
  recentTransactionsLoader: RecentTransactionsLoader,
  private val pinnedReports: PinnedReports,
  private val bankSync: HomeBankSync,
  server: BudgetServer,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  // Bank sync goes through the server, so without one there's nothing to choose between
  val canBankSync: Boolean = server is Remote

  private val lastSyncResult = MutableStateFlow<SyncResult?>(null)

  private var retries by mutableIntStateOf(0)

  val state: StateFlow<HomeState> =
    viewModelScope.launchMolecule(Immediate) {
      val budgetName by remember { localPreferences.observe(BudgetName) }.collectAsState()
      val cardOrder by remember { localPreferences.observe(HomeCardOrder) }.collectAsState()

      val thisMonthFlow =
        remember(retries) {
          thisMonthLoader.observe().map { it.toCardState() }.orFailed("this month", Failed)
        }
      val thisMonth by thisMonthFlow.collectAsState(initial = Loading)

      val attentionFlow =
        remember(retries) {
          needsAttentionLoader
            .observe()
            .map { it.toCardState() }
            .orFailed("needs attention", Failed)
        }
      val attention by attentionFlow.collectAsState(initial = Loading)

      val accountsFlow =
        remember(retries) {
          accountsSummaryLoader.observe().map { it.toCardState() }.orFailed("accounts", Failed)
        }
      val accounts by accountsFlow.collectAsState(initial = Loading)

      val upcomingFlow =
        remember(retries) {
          upcomingSchedulesLoader.observe().map { it.toCardState() }.orFailed("upcoming", Failed)
        }
      val upcoming by upcomingFlow.collectAsState(initial = Loading)

      val recentFlow =
        remember(retries) {
          recentTransactionsLoader
            .observe(MAX_RECENT_ROWS)
            .map { it.toRecentCardState() }
            .orFailed("recent transactions", Failed)
        }
      val recent by recentFlow.collectAsState(initial = Loading)

      val reportsFlow =
        remember(retries) {
          pinnedReports.observe().map { it.toCardState() }.orFailed("reports", Failed)
        }
      val reports by reportsFlow.collectAsState(initial = Loading)

      val bankSyncFlow =
        remember(retries) {
          bankSync.observe().map { it.toCardState() }.orFailed("bank sync", Failed)
        }
      val bankSyncLoaded by bankSyncFlow.collectAsState(initial = Loading)
      val syncResult by lastSyncResult.collectAsState()
      val bankSync = bankSyncLoaded.withResult(syncResult)

      val reportChoicesFlow = remember(retries) { pinnedReports.observeChoices().orNoChoices() }
      val reportChoices by reportChoicesFlow.collectAsState(initial = persistentListOf())

      // Cards all load together rather than popping in one at a time. Retries keep the old values,
      // so this only holds them back on the first load
      val isLoading =
        thisMonth == Loading ||
          attention == Loading ||
          upcoming == Loading ||
          recent == Loading ||
          accounts == Loading ||
          reports == Loading ||
          bankSync == Loading

      HomeState(
        budgetName = budgetName,
        thisMonth = if (isLoading) Loading else thisMonth,
        attention = if (isLoading) Loading else attention,
        upcoming = if (isLoading) Loading else upcoming,
        recent = if (isLoading) Loading else recent,
        accounts = if (isLoading) Loading else accounts,
        reports = if (isLoading) Loading else reports,
        bankSync = if (isLoading) Loading else bankSync,
        reportChoices = reportChoices,
        cards = remember(cardOrder) { homeCardOrder(cardOrder) },
      )
    }

  init {
    viewModelScope.launch {
      bankSync.results().collect { result -> lastSyncResult.update { result } }
    }
  }

  // Restarts every source. Cards that were fine keep showing what they had
  fun retry() {
    retries++
  }

  // Syncs one linked account, unless a sync is already running
  fun syncAccount(id: AccountId) {
    bankSync.start(id)
  }

  fun swap(card: HomeCardType, other: HomeCardType) {
    localPreferences.update { meta ->
      val order = homeCardOrder(meta[HomeCardOrder]).swapping(card, other)
      meta.set(HomeCardOrder, order.map { it.name })
    }
  }

  fun reorder(cards: List<HomeCardType>) {
    localPreferences.update { meta ->
      val order = homeCardOrder(meta[HomeCardOrder]).reordering(cards)
      meta.set(HomeCardOrder, order.map { it.name })
    }
  }

  fun pinReport(id: WidgetId) {
    viewModelScope.launch { pinnedReports.pin(id) }
  }

  fun unpinReport(id: WidgetId) {
    viewModelScope.launch { pinnedReports.unpin(id) }
  }

  fun replaceReport(old: WidgetId, new: WidgetId) {
    viewModelScope.launch { pinnedReports.replace(old, new) }
  }

  // A failing source only takes down its own card
  private fun <S> Flow<S>.orFailed(card: String, failed: S): Flow<S> = catch { e ->
    log.e(TAG, e) { "Failed loading $card card" }
    emit(failed)
  }

  // Picking is a nicety, so a failure just leaves nothing to pick
  private fun Flow<ImmutableList<ReportPage>>.orNoChoices() = catch { e ->
    log.e(TAG, e) { "Failed loading report choices" }
    emit(persistentListOf())
  }

  private fun ThisMonth.toCardState(): ThisMonthCardState =
    when (val budget = budget) {
      is Envelope ->
        ThisMonthCardState.Envelope(
          month = budget.month,
          daysLeft = daysLeft,
          spent = -budget.spent,
          budgeted = budget.budgeted,
          toBudget = budget.toBudget,
        )

      is Tracking ->
        ThisMonthCardState.Tracking(
          month = budget.month,
          daysLeft = daysLeft,
          spent = -budget.spent,
          budgeted = budget.budgeted,
          income = budget.income,
          incomeBudgeted = budget.incomeBudgeted,
        )
    }

  // In priority order
  private fun NeedsAttention.toCardState(): AttentionCardState {
    val items = buildList {
      if (failedAccounts.size > MAX_SYNC_FAILURE_ROWS) {
        +AttentionItem.SyncFailedMany(failedAccounts.size)
      } else {
        failedAccounts.forEach { +AttentionItem.SyncFailed(it.id, it.name, it.status) }
      }
      if (uncategorisedCount > 0) +AttentionItem.Uncategorised(uncategorisedCount)
      if (overspent.isNotEmpty()) +AttentionItem.Overspent(overspent)
      if (overdueSchedules > 0) +AttentionItem.OverdueSchedules(overdueSchedules)
    }
    return if (items.isEmpty()) Empty else AttentionCardState.Loaded(items.toPersistentList())
  }

  private fun UpcomingSchedules.toCardState(): UpcomingCardState =
    if (schedules.isEmpty()) {
      Empty
    } else {
      UpcomingCardState.Loaded(
        length = length,
        today = today,
        schedules = schedules.take(MAX_UPCOMING_ROWS).toImmutableList(),
        hiddenCount = (schedules.size - MAX_UPCOMING_ROWS).coerceAtLeast(0),
        total = total,
      )
    }

  private fun ImmutableList<RecentTransaction>.toRecentCardState(): RecentCardState =
    if (isEmpty()) Empty else RecentCardState.Loaded(this)

  private fun List<PinnedReport>.toCardState(): ReportsCardState =
    if (isEmpty()) {
      Empty
    } else {
      ReportsCardState.Loaded(toImmutableList(), canPinMore = size < MAX_PINNED_REPORTS)
    }

  // Closed accounts aren't shown on the card
  private fun AccountsSummary.toCardState(): AccountsCardState =
    if (onBudget.accounts.isEmpty() && offBudget.accounts.isEmpty()) {
      Empty
    } else {
      AccountsCardState.Loaded(this, recent = mostRecentlyActive(MAX_COLLAPSED_ACCOUNTS))
    }

  private fun BankSyncOverview.toCardState(): BankSyncCardState =
    if (accounts.isEmpty()) {
      Empty
    } else {
      BankSyncCardState.Loaded(
        accounts = accounts.take(MAX_BANK_SYNC_ROWS).toImmutableList(),
        hiddenCount = (accounts.size - MAX_BANK_SYNC_ROWS).coerceAtLeast(0),
        summary = headline(),
        syncing = progress,
        result = null,
        canSync = bankSync.canSync,
      )
    }

  // A running sync replaces the last one's result
  private fun BankSyncCardState.withResult(result: SyncResult?): BankSyncCardState =
    if (this is Loaded && syncing == null) copy(result = result) else this

  private companion object {
    const val TAG = "HomeViewModel"
  }
}

private const val MAX_UPCOMING_ROWS = 5
private const val MAX_RECENT_ROWS = 5
private const val MAX_SYNC_FAILURE_ROWS = 3
private const val MAX_COLLAPSED_ACCOUNTS = 5
private const val MAX_BANK_SYNC_ROWS = 4
