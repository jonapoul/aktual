package aktual.prefs

import aktual.budget.model.BudgetId
import aktual.core.model.CrashFile
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.tls.TrustedCertificate

/** Prefs which are kept on this device, but apply across all budgets */
interface AppPreferences {
  val token: NullablePreference<Token>
  val serverUrl: NullablePreference<ServerUrl>
  val mostRecentNumBudgets: Preference<Int>
  val lastOpenedBudgetId: NullablePreference<BudgetId>
  val lastSeenCrash: NullablePreference<CrashFile>
  val checkForNightlyUpdates: Preference<Boolean>
  val trustedCertificates: Preference<List<TrustedCertificate>>
  val pinSidebar: NullablePreference<Boolean>
  val recordApiCalls: Preference<Boolean>
  val recordSyncData: Preference<Boolean>
}
