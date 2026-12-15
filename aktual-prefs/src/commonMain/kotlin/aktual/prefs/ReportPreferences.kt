package aktual.prefs

import aktual.budget.model.DashboardView

interface ReportPreferences {
  val dashboardView: Preference<DashboardView>
}
