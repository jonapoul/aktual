package aktual.about.ui.info

import androidx.compose.runtime.Immutable

@Immutable internal sealed interface InfoAction

internal value object NavBack : InfoAction

internal value object ViewLicenses : InfoAction

internal value object CheckUpdates : InfoAction

internal value object ReportIssue : InfoAction

internal value object ManageStorage : InfoAction

internal value object AppLogs : InfoAction

internal value object ViewCrashReports : InfoAction

internal value class OpenUrl(val url: String) : InfoAction
