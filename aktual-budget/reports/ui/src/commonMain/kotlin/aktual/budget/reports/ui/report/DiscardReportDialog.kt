package aktual.budget.reports.ui.report

import aktual.core.l10n.Strings
import aktual.core.ui.DiscardChangesDialog
import androidx.compose.runtime.Composable

// Asks before leaving a report with unsaved changes
@Composable
internal fun DiscardReportDialog(
  onDiscard: () -> Unit,
  onCancel: () -> Unit,
  message: String = Strings.reportsDiscardMessage,
) =
  DiscardChangesDialog(
    title = Strings.commonDiscardChanges,
    message = message,
    confirm = Strings.commonDiscard,
    cancel = Strings.commonKeepEditing,
    onDiscard = onDiscard,
    onCancel = onCancel,
  )
