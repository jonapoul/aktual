package aktual.budget.model

/** packages/loot-core/src/server/prefs.ts#BUDGET_TYPES */
enum class BudgetType(val value: String) {
  Envelope("envelope"),
  Tracking("tracking");

  override fun toString(): String = value

  companion {
    fun from(value: String?): BudgetType? = entries.firstOrNull { it.value == value }
  }
}
