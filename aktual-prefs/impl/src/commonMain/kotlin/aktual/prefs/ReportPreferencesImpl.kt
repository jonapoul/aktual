package aktual.prefs

import aktual.budget.model.DashboardView
import aktual.di.AppScope
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.zacsweers.metro.ContributesBinding

@ContributesBinding(AppScope::class)
class ReportPreferencesImpl(dataStore: DataStore<Preferences>) : ReportPreferences {
  override val dashboardView: Preference<DashboardView> =
    dataStore
      .translated(
        key = stringPreferencesKey("reportsDashboardView"),
        default = DashboardView.Grid,
        translator = enumStringTranslator(),
      )
      .required()
}
