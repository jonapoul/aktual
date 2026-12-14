package aktual.budget.reports.ui.dashboard

import aktual.budget.model.WidgetId
import aktual.budget.reports.components.PER_TRANSACTION_META
import aktual.budget.reports.components.PREVIEW_CASH_FLOW_META
import aktual.budget.reports.components.PREVIEW_NET_WORTH_META
import aktual.budget.reports.vm.ReportMeta
import aktual.budget.reports.vm.dashboard.DashboardItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal val PREVIEW_DASHBOARD_ITEM_1 =
  DashboardItem(id = WidgetId("abc-123"), x = 0, y = 0, meta = PREVIEW_CASH_FLOW_META)

internal val PREVIEW_DASHBOARD_ITEM_2 =
  DashboardItem(id = WidgetId("def-456"), x = 4, y = 0, meta = PREVIEW_NET_WORTH_META)

internal val PREVIEW_DASHBOARD_ITEM_3 =
  DashboardItem(id = WidgetId("xyz-789"), x = 8, y = 0, meta = PER_TRANSACTION_META)

// A full page in mixed sizes, to show off the grid
internal val PREVIEW_DASHBOARD_ITEMS: ImmutableList<DashboardItem> =
  persistentListOf(
    PREVIEW_DASHBOARD_ITEM_1,
    PREVIEW_DASHBOARD_ITEM_2,
    PREVIEW_DASHBOARD_ITEM_3,
    previewItem(id = "4", x = 0, y = 2, width = 8, height = 3, PREVIEW_NET_WORTH_META),
    previewItem(id = "5", x = 8, y = 2, width = 4, height = 3, PREVIEW_CASH_FLOW_META),
    previewItem(id = "6", x = 0, y = 5, width = 6, height = 2, PER_TRANSACTION_META),
    previewItem(id = "7", x = 6, y = 5, width = 6, height = 2, PREVIEW_NET_WORTH_META),
    previewItem(id = "8", x = 0, y = 7, width = 4, height = 2, PREVIEW_CASH_FLOW_META),
    previewItem(id = "9", x = 4, y = 7, width = 4, height = 2, PER_TRANSACTION_META),
    previewItem(id = "10", x = 8, y = 7, width = 4, height = 2, PREVIEW_NET_WORTH_META),
  )

private fun previewItem(id: String, x: Int, y: Int, width: Int, height: Int, meta: ReportMeta) =
  DashboardItem(WidgetId(id), x, y, meta, width, height)
