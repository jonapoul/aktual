package aktual.core.nav

import aktual.core.model.CrashFile
import androidx.navigation3.runtime.NavKey
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable data object InfoNavRoute : NavKey

@Serializable data object LicensesNavRoute : NavKey

@Serializable data object ManageStorageNavRoute : NavKey

@Serializable data object LogsNavRoute : NavKey

@Serializable value class LogDayNavRoute(val date: LocalDate) : NavKey

@Serializable data object CrashReportsNavRoute : NavKey

@Serializable value class CrashReportNavRoute(val file: CrashFile) : NavKey
