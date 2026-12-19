package aktual.budget.budgeting.domain

import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import kotlin.jvm.JvmInline
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.YearMonth

/**
 * Budgets a month from goal templates, for packages/loot-core/src/server/budget/goal-template.ts.
 * Templates in the notes of categories that don't use automations are stored first, as upstream.
 */
interface TemplateRunner {
  fun observeEnabled(): Flow<Boolean>

  // Every category's templates, checked against the month without changing anything
  suspend fun check(month: YearMonth): TemplateOutcome

  // Only fills in unbudgeted categories unless overwriting
  suspend fun applyMonth(month: YearMonth, overwrite: Boolean): TemplateOutcome

  suspend fun applyCategory(month: YearMonth, category: CategoryId): TemplateOutcome

  // The group's visible categories
  suspend fun applyGroup(month: YearMonth, group: CategoryGroupId): TemplateOutcome
}

sealed interface TemplateOutcome {
  // Nothing was budgeted
  @JvmInline value class Failed(val errors: List<CategoryError>) : TemplateOutcome

  value object Passed : TemplateOutcome

  // How many categories were budgeted. The token is null if nothing changed
  value class Applied(val count: Int, val token: UndoToken?, val pastTargets: List<PastTarget>) :
    TemplateOutcome
}

value class CategoryError(val category: String, val error: TemplateError)

// A target that was skipped because its month has passed
value class PastTarget(val category: String, val amount: Double, val month: YearMonth)
