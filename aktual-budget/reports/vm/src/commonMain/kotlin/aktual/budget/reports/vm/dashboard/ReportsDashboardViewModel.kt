package aktual.budget.reports.vm.dashboard

import aktual.budget.db.dao.CustomReportsDao
import aktual.budget.db.dao.DashboardDao
import aktual.budget.model.CustomReportId
import aktual.budget.model.DashboardPageId
import aktual.budget.model.DashboardView
import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.AgeOfMoneyReportMeta
import aktual.budget.reports.vm.BalanceForecastReportMeta
import aktual.budget.reports.vm.BudgetAnalysisReportMeta
import aktual.budget.reports.vm.CalendarReportMeta
import aktual.budget.reports.vm.CashFlowReportMeta
import aktual.budget.reports.vm.ChartData
import aktual.budget.reports.vm.ChartDataLoader
import aktual.budget.reports.vm.CrossoverReportMeta
import aktual.budget.reports.vm.CustomReportMeta
import aktual.budget.reports.vm.CustomReportSync
import aktual.budget.reports.vm.DashboardSync
import aktual.budget.reports.vm.FormulaReportMeta
import aktual.budget.reports.vm.MarkdownReportMeta
import aktual.budget.reports.vm.MonteCarloReportMeta
import aktual.budget.reports.vm.NetWorthReportMeta
import aktual.budget.reports.vm.SankeyReportMeta
import aktual.budget.reports.vm.SpendingReportMeta
import aktual.budget.reports.vm.SummaryFontSizeMode
import aktual.budget.reports.vm.SummaryReportMeta
import aktual.budget.reports.vm.UnsupportedReportMeta
import aktual.budget.reports.vm.dashboard.ReportsDashboardEvent.RemoveFailed
import aktual.budget.reports.vm.dashboard.ReportsDashboardEvent.RestoreFailed
import aktual.budget.reports.vm.pinned.PinnedReports
import aktual.budget.reports.vm.pinned.PinnedReports.Companion.MAX_PINNED_REPORTS
import aktual.budget.reports.vm.search.ReportsSearch
import aktual.budget.reports.vm.search.SearchReportsState
import aktual.core.utils.runSuspendCatching
import aktual.di.BudgetCoroutineScope
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.ReportPreferences
import aktual.prefs.asStateFlow
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList") // Injected
@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class ReportsDashboardViewModel
internal constructor(
  private val chartDataLoader: ChartDataLoader,
  dashboardDao: DashboardDao,
  private val sync: DashboardSync,
  private val pages: DashboardPages,
  decoder: DashboardItemDecoder,
  private val pinned: PinnedReports,
  private val customReports: CustomReportSync,
  customReportsDao: CustomReportsDao,
  search: ReportsSearch,
  private val preferences: ReportPreferences,
  private val budgetScope: BudgetCoroutineScope,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val createReportChannel = Channel<DashboardPageId>()
  val createReportEvents: Flow<DashboardPageId> = createReportChannel.receiveAsFlow()

  private val mutableEvents =
    MutableSharedFlow<ReportsDashboardEvent>(
      replay = 0,
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )
  val events: SharedFlow<ReportsDashboardEvent> = mutableEvents.asSharedFlow()

  private val mutableQuery = MutableStateFlow("")
  val query: StateFlow<String> = mutableQuery

  // Reports across every page matching query, shown in place of the page while searching
  val searchState: StateFlow<SearchReportsState> =
    search.results(mutableQuery).stateIn(viewModelScope, Eagerly, initialValue = NoQuery)

  val allPages: StateFlow<ImmutableList<DashboardPage>> =
    pages.all
      .map { it.toImmutableList() }
      .stateIn(viewModelScope, Eagerly, initialValue = persistentListOf())

  // Page and items change together, so the UI never shows one page's items under another's state
  val content: StateFlow<DashboardContent> =
    pages.selected
      .flatMapLatest { page ->
        if (page == null) {
          flowOf(DashboardContent(page = null, items = persistentListOf()))
        } else {
          dashboardDao.observeShownOnPage(page.id).map { widgets ->
            DashboardContent(page, widgets.mapNotNull(decoder::decode).toImmutableList())
          }
        }
      }
      .stateIn(viewModelScope, Eagerly, initialValue = DashboardContent(page = null, items = null))

  val pinnedIds: StateFlow<ImmutableSet<WidgetId>> =
    pinned.ids
      .map { it.toImmutableSet() }
      .stateIn(viewModelScope, Eagerly, initialValue = persistentSetOf())

  val canPin: StateFlow<Boolean> =
    pinned.ids
      .map { it.size < MAX_PINNED_REPORTS }
      .stateIn(viewModelScope, Eagerly, initialValue = false)

  // A custom report can't be renamed to another's name
  val customReportNames: StateFlow<ImmutableMap<CustomReportId, String>> =
    customReportsDao
      .observeNames()
      .map { it.toImmutableMap() }
      .stateIn(viewModelScope, Eagerly, initialValue = persistentMapOf())

  val view: StateFlow<DashboardView> = preferences.dashboardView.asStateFlow(viewModelScope)

  fun setView(view: DashboardView) {
    viewModelScope.launch { preferences.dashboardView.set(view) }
  }

  fun setQuery(query: String) {
    mutableQuery.update { query }
  }

  fun selectPage(id: DashboardPageId) = pages.select(id)

  fun createReport() {
    viewModelScope.launch { createReportChannel.send(pages.selectedOrCreate()) }
  }

  fun createPage(name: String) {
    log.d { "Creating dashboard page $name" }
    viewModelScope.launch { pages.create(name) }
  }

  fun renamePage(id: DashboardPageId, name: String) {
    log.d { "Renaming dashboard page $id to $name" }
    viewModelScope.launch { pages.rename(id, name) }
  }

  fun deletePage(id: DashboardPageId) {
    log.d { "Deleting dashboard page $id" }
    viewModelScope.launch { pages.delete(id) }
  }

  fun renameReport(item: DashboardItem, name: String) {
    log.d { "Renaming report ${item.id} to $name" }
    viewModelScope.launch {
      when (val meta = item.meta) {
        is AgeOfMoneyReportMeta,
        is BalanceForecastReportMeta,
        is BudgetAnalysisReportMeta,
        is CalendarReportMeta,
        is CashFlowReportMeta,
        is CrossoverReportMeta,
        is FormulaReportMeta,
        is MonteCarloReportMeta,
        is NetWorthReportMeta,
        is SankeyReportMeta,
        is SpendingReportMeta,
        is SummaryReportMeta -> sync.renameWidget(item.id, name)

        // Not nameable
        is MarkdownReportMeta,
        is UnsupportedReportMeta -> log.w(TAG) { "Can't rename ${item.id}: $meta" }

        // Named, but it's stored in a separate table
        is CustomReportMeta -> renameCustomReport(meta.id, name)
      }
    }
  }

  private suspend fun renameCustomReport(id: CustomReportId, name: String) {
    val error = customReports.validateName(name, id)
    if (error == null) {
      sync.renameCustomReport(id, name)
    } else {
      log.w { "Can't rename $id to '$name': $error" }
    }
  }

  fun setNumberSize(id: WidgetId, mode: SummaryFontSizeMode) {
    log.d { "Setting number size of $id to $mode" }
    viewModelScope.launch { sync.setNumberSize(id, mode) }
  }

  fun pinReport(id: WidgetId) {
    log.d { "Pinning report $id to home" }
    viewModelScope.launch { pinned.pin(id) }
  }

  fun unpinReport(id: WidgetId) {
    log.d { "Unpinning report $id from home" }
    viewModelScope.launch { pinned.unpin(id) }
  }

  fun reorderReports(order: List<WidgetId>) {
    val page = content.value.page ?: return
    log.d { "Reordering reports on ${page.id}" }
    viewModelScope.launch { sync.reorderWidgets(page.id, order) }
  }

  fun deleteReport(id: WidgetId) {
    log.d { "Deleting report $id" }
    viewModelScope.launch {
      runSuspendCatching {
        sync.deleteWidget(id)
        mutableEvents.tryEmit(ReportsDashboardEvent.Removed(id))
      }
        .onFailure { e ->
          log.e(TAG, e) { "Failed deleting report $id" }
          mutableEvents.tryEmit(RemoveFailed)
        }
    }
  }

  // The undo snackbar can outlive this screen, so the restore can't be tied to viewModelScope
  fun undoDelete(id: WidgetId) {
    log.d { "Restoring report $id" }
    budgetScope.launch {
      runSuspendCatching { sync.restoreWidget(id) }
        .onFailure { e ->
          log.e(TAG, e) { "Failed restoring report $id" }
          mutableEvents.tryEmit(RestoreFailed)
        }
    }
  }

  // Deletes the saved custom report, and takes this widget off the dashboard with it
  fun deleteSavedReport(item: DashboardItem) {
    val meta = item.meta as? CustomReportMeta ?: return
    log.d { "Deleting custom report ${meta.id} shown by ${item.id}" }
    viewModelScope.launch {
      sync.deleteCustomReport(meta.id)
      sync.deleteWidget(item.id)
    }
  }

  fun observeChartData(item: DashboardItem): Flow<ChartData> = chartDataLoader.load(item.meta)

  private companion object {
    const val TAG = "ReportsDashboardViewModel"
  }
}
