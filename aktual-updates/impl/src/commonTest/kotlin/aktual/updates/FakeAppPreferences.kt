package aktual.updates

import aktual.budget.model.BudgetId
import aktual.core.model.CrashFile
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.tls.TrustedCertificate
import aktual.prefs.AppPreferences
import aktual.prefs.NullablePreference
import aktual.prefs.Preference
import aktual.test.InMemoryNullablePreference
import aktual.test.InMemoryPreference

// In memory, so changes reach collectors on the test scheduler rather than a DataStore thread
internal class FakeAppPreferences(checkForNightlyUpdates: Boolean) : AppPreferences {
  override val token: NullablePreference<Token> = InMemoryNullablePreference()
  override val serverUrl: NullablePreference<ServerUrl> = InMemoryNullablePreference()
  override val mostRecentNumBudgets: Preference<Int> = InMemoryPreference(3)
  override val lastOpenedBudgetId: NullablePreference<BudgetId> = InMemoryNullablePreference()
  override val lastSeenCrash: NullablePreference<CrashFile> = InMemoryNullablePreference()
  override val checkForNightlyUpdates: Preference<Boolean> =
    InMemoryPreference(checkForNightlyUpdates)
  override val trustedCertificates: Preference<List<TrustedCertificate>> =
    InMemoryPreference(emptyList())
  override val pinSidebar: NullablePreference<Boolean> = InMemoryNullablePreference()
  override val recordApiCalls: Preference<Boolean> = InMemoryPreference(false)
  override val recordSyncData: Preference<Boolean> = InMemoryPreference(false)
}
