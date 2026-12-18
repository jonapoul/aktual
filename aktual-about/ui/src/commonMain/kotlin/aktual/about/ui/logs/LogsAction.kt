package aktual.about.ui.logs

import aktual.about.model.LogExportTarget
import aktual.about.vm.logs.LogExportScope
import androidx.compose.runtime.Immutable
import kotlinx.datetime.LocalDate
import logcat.LogPriority

@Immutable internal sealed interface LogsAction

internal value object NavBack : LogsAction

internal value class OpenDay(val date: LocalDate) : LogsAction

internal value object DeleteAll : LogsAction

internal value class DeleteDay(val date: LocalDate) : LogsAction

internal value class Export(val scope: LogExportScope, val target: LogExportTarget) : LogsAction

internal value class SetQuery(val query: String) : LogsAction

internal value class TogglePriority(val priority: LogPriority) : LogsAction

internal value class AddTag(val tag: String) : LogsAction

internal value class RemoveTag(val tag: String) : LogsAction

internal value object Pause : LogsAction

internal value object Resume : LogsAction
