package aktual.budget.reports.vm.report

import aktual.budget.db.dao.CustomReportsDao
import aktual.budget.db.dao.DashboardDao
import aktual.budget.model.CustomReportId
import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.CustomReportConfig
import aktual.budget.reports.vm.CustomReportMeta
import aktual.budget.reports.vm.dashboard.DashboardItemDecoder
import aktual.budget.reports.vm.toConfig
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Inject
@OptIn(ExperimentalCoroutinesApi::class)
internal class SavedReportLoader(
  private val dashboardDao: DashboardDao,
  private val decoder: DashboardItemDecoder,
  private val customReports: CustomReportsDao,
) {
  // The custom report a dashboard widget shows, following both the widget and the report row
  fun observe(id: WidgetId): Flow<SavedReport> =
    dashboardDao
      .observeById(id)
      .map { widget -> widget?.let(decoder::decode)?.meta as? CustomReportMeta }
      .distinctUntilChanged()
      .flatMapLatest(::observe)

  fun observeNames(): Flow<Map<CustomReportId, String>> = customReports.observeNames()

  private fun observe(meta: CustomReportMeta?): Flow<SavedReport> =
    if (meta == null) {
      flowOf(NotFound)
    } else {
      customReports.observe(meta.id).map { row ->
        if (row == null || row.tombstone == true) {
          SavedReport.NotFound
        } else {
          SavedReport.Found(meta, row.name.orEmpty(), row.toConfig())
        }
      }
    }
}

internal sealed interface SavedReport {
  value object Loading : SavedReport

  value object NotFound : SavedReport

  // A null config means the row can't be read
  value class Found(
    val meta: CustomReportMeta,
    val name: String,
    val config: CustomReportConfig?,
  ) : SavedReport
}
