package aktual.crashes.ui

import aktual.about.model.LogExportTarget
import aktual.core.model.CrashFile
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface CrashesAction

internal value object NavBack : CrashesAction

internal value class Open(val file: CrashFile) : CrashesAction

internal value class Delete(val file: CrashFile) : CrashesAction

internal value object DeleteAll : CrashesAction

internal value class Export(val includeLogs: Boolean, val target: LogExportTarget) : CrashesAction

internal value object ReportIssue : CrashesAction
