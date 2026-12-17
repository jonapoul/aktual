package aktual.budget.reports.ui.dashboard

import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.HostedSheet
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetPage
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

// Asks whether to only take a custom report off the dashboard, or delete the saved report too
@Composable
internal fun DeleteReportSheet(
  name: String?,
  onRemove: () -> Unit,
  onDeleteReport: () -> Unit,
  onDismiss: () -> Unit,
) =
  HostedSheet(onDismiss = onDismiss) {
    DeleteReportSheetContent(
      name = name,
      onRemove = { close(onRemove) },
      onDeleteReport = { close(onDeleteReport) },
    )
  }

@Composable
private fun DeleteReportSheetContent(
  name: String?,
  onRemove: () -> Unit,
  onDeleteReport: () -> Unit,
) =
  SheetPage(
    title =
      if (name.isNullOrBlank()) {
        Strings.reportsDashboardDeleteReportUntitled
      } else {
        Strings.commonDeleteTitle(name)
      },
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.reportsDashboardDeleteReportRemove,
        variant = Secondary,
        onClick = onRemove,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        kind = Destructive,
        text = Strings.reportsDashboardDeleteReportSaved,
        onClick = onDeleteReport,
      )
    },
  ) {
    Text(
      text = Strings.reportsDashboardDeleteReportSavedMessage,
      style = typography.bodyMedium,
    )
  }

@Preview
@Composable
private fun PreviewDeleteReportSheet(
  @PreviewParameter(DeleteReportSheetProvider::class) params: ColorParams<String?>,
) =
  PreviewWithColorParams(params) {
    DeleteReportSheetContent(name = params.data, onRemove = {}, onDeleteReport = {})
  }

private class DeleteReportSheetProvider : ColorParamsProvider<String?>("Net worth", null)
