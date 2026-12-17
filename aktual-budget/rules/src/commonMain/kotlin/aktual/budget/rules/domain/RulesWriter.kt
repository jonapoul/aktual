package aktual.budget.rules.domain

import aktual.budget.model.RuleId

// Saves, deletes and restores rules, and syncs the change
interface RulesWriter {
  suspend fun save(rule: Rule)

  suspend fun delete(id: RuleId)

  // Undoes delete
  suspend fun restore(id: RuleId)
}
