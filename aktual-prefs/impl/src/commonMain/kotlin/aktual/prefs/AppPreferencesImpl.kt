package aktual.prefs

import aktual.budget.model.BudgetId
import aktual.core.model.CrashFile
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.tls.TrustedCertificate
import aktual.di.AppScope
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.zacsweers.metro.ContributesBinding

@ContributesBinding(AppScope::class)
class AppPreferencesImpl(dataStore: DataStore<Preferences>) : AppPreferences {
  override val token: NullablePreference<Token> =
    dataStore.translated(
      key = stringPreferencesKey("token"),
      default = null,
      translator = toStringTranslator(::Token, Token::value),
    )

  override val serverUrl: NullablePreference<ServerUrl> =
    dataStore.translated(
      key = stringPreferencesKey("serverUrl"),
      default = null,
      translator = toStringTranslator(::ServerUrl),
    )

  override val mostRecentNumBudgets: Preference<Int> =
    dataStore.int(key = intPreferencesKey("mostRecentNumBudgets"), default = 3).required()

  override val lastOpenedBudgetId: NullablePreference<BudgetId> =
    dataStore.translated(
      key = stringPreferencesKey("lastOpenedBudgetId"),
      default = null,
      translator = toStringTranslator(::BudgetId),
    )

  override val lastSeenCrash: NullablePreference<CrashFile> =
    dataStore.translated(
      key = stringPreferencesKey("lastSeenCrash"),
      default = null,
      translator = toStringTranslator(::CrashFile),
    )

  override val checkForNightlyUpdates: Preference<Boolean> =
    dataStore
      .boolean(key = booleanPreferencesKey("checkForNightlyUpdates"), default = false)
      .required()

  override val trustedCertificates: Preference<List<TrustedCertificate>> =
    dataStore
      .translated(
        key = stringPreferencesKey("trustedCertificates"),
        default = emptyList(),
        translator = TrustedCertificatesTranslator,
      )
      .required()

  override val pinSidebar: NullablePreference<Boolean> =
    dataStore.boolean(key = booleanPreferencesKey("pinSidebar"), default = null)

  override val recordApiCalls: Preference<Boolean> =
    dataStore.boolean(key = booleanPreferencesKey("recordApiCalls"), default = false).required()

  override val recordSyncData: Preference<Boolean> =
    dataStore.boolean(key = booleanPreferencesKey("recordSyncData"), default = false).required()
}
