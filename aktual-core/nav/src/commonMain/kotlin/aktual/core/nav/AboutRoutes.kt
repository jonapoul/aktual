package aktual.core.nav

import aktual.core.model.CrashFile
import androidx.navigation3.runtime.NavKey
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable value object InfoNavRoute : NavKey

@Serializable value object LicensesNavRoute : NavKey

@Serializable value object ManageStorageNavRoute : NavKey

@Serializable value object LogsNavRoute : NavKey

@Serializable value class LogDayNavRoute(val date: LocalDate) : NavKey

@Serializable value object CrashReportsNavRoute : NavKey

@Serializable value class CrashReportNavRoute(val file: CrashFile) : NavKey
