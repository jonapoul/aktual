package aktual.budget.model

// How the reports dashboard lays out its reports on wide screens. Narrow ones always use rows
enum class DashboardView(override val value: String) : SerializableByString {
  Grid("grid"),
  Rows("rows"),
}
