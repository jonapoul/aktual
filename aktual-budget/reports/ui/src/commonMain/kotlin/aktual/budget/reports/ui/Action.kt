package aktual.budget.reports.ui

import aktual.budget.model.DashboardPageId
import aktual.budget.model.WidgetId
import aktual.budget.reports.components.ChartAction
import aktual.budget.reports.vm.ReportMeta
import aktual.budget.reports.vm.SummaryFontSizeMode
import aktual.budget.reports.vm.dashboard.DashboardItem
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList

@Immutable
internal sealed interface Action {
  data object NavBack : Action

  @JvmInline value class OpenItem(val id: WidgetId) : Action

  data class Rename(val item: DashboardItem, val name: String) : Action

  data class SetNumberSize(val id: WidgetId, val mode: SummaryFontSizeMode) : Action

  @JvmInline value class Delete(val id: WidgetId) : Action

  @JvmInline value class DeleteSavedReport(val item: DashboardItem) : Action

  @JvmInline value class Pin(val id: WidgetId) : Action

  @JvmInline value class Unpin(val id: WidgetId) : Action

  @JvmInline value class Chart(val action: ChartAction) : Action

  // Changes the report's draft settings, saved by [SaveSettings]
  @JvmInline value class EditSettings(val transform: (ReportMeta) -> ReportMeta) : Action

  data object SaveSettings : Action

  // Throws away unsaved changes to the settings, staying on the report
  data object RevertSettings : Action

  data object CreateNewReport : Action

  data object OpenSearch : Action

  data object CloseSearch : Action

  @JvmInline value class SetQuery(val query: String) : Action

  @JvmInline value class SelectPage(val id: DashboardPageId) : Action

  @JvmInline value class CreatePage(val name: String) : Action

  data class RenamePage(val id: DashboardPageId, val name: String) : Action

  @JvmInline value class DeletePage(val id: DashboardPageId) : Action

  @JvmInline value class Reorder(val order: ImmutableList<WidgetId>) : Action
}
