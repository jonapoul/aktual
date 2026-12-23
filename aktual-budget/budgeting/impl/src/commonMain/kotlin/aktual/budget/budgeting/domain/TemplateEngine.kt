package aktual.budget.budgeting.domain

import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.budget.model.Goal
import aktual.budget.model.Template
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus

internal data class TemplateBudget(val category: CategoryId, val budgeted: Amount, val goal: Goal?)

internal sealed interface TemplateResult {
  data class Failed(val errors: Map<CategoryId, TemplateError>) : TemplateResult

  data class Computed(
    val budgets: List<TemplateBudget>,
    // Categories with a goal from templates they no longer have
    val clearedGoals: List<CategoryId>,
    // Targets with no effect, as their month has passed
    val expired: Map<CategoryId, List<Template>>,
  ) : TemplateResult
}

// packages/loot-core/src/server/budget/goal-template.ts computeTemplates(). Only fills in
// categories with nothing budgeted, unless overwriting. Hidden ones only run when named in [only]
internal suspend fun computeTemplates(
  data: TemplateData,
  templates: Map<CategoryId, List<Template>>,
  overwrite: Boolean,
  only: Set<CategoryId>? = null,
): TemplateResult {
  val categories = data.month.templateCategories(only)
  val selected = categories.filter { it.id in templates && (overwrite || it.budgeted == Zero) }

  val errors = buildMap {
    for (category in selected) {
      val error = templates.getValue(category.id).findError(data.month, data.schedules)
      if (error != null) put(category.id, error)
    }
  }
  if (errors.isNotEmpty()) return TemplateResult.Failed(errors)

  val previous = data.month(data.month.month.minus(1, MONTH))
  val [expired, active] =
    selected
      .map { CategoryTemplates(templates.getValue(it.id), it, data, previous.carriedInto(it)) }
      .partition { it.isExpired }
  active.run(data.month.available)

  val orphans = categories.filter { it.id !in templates } + expired.map { it.category }
  return TemplateResult.Computed(
    budgets = active.map { it.result() },
    clearedGoals = orphans.filter { it.goal != null }.map { it.id },
    expired = (expired + active).expiredTargets(data.currentMonth),
  )
}

// Income only takes templates in tracking budgets
private fun BudgetMonth.templateCategories(only: Set<CategoryId>?): List<CategoryMonth> {
  val hiddenGroups = groups.filter { it.isHidden }.map { it.id }.toSet()
  return categories
    .filter { if (only == null) !it.isHidden && it.group !in hiddenGroups else it.id in only }
    .filter { this is Tracking || !it.isIncome }
}

private val BudgetMonth.available: Long
  get() =
    when (this) {
      is Envelope -> toBudget
      is Tracking -> incomeBudgeted - budgeted
    }.toLong()

// Tracking budgets only keep a balance that rolls over, envelope budgets only drop overspending
private fun BudgetMonth?.carriedInto(category: CategoryMonth): Long {
  val last = this?.categories?.firstOrNull { it.id == category.id }
  return when {
    last == null || category.isIncome -> 0
    last.carryover || this is Envelope && last.balance > Zero -> last.balance.toLong()
    else -> 0
  }
}

private suspend fun List<CategoryTemplates>.run(toBudget: Long) {
  // What these categories already have is budgeted again
  var available =
    toBudget + sumOf { it.limitExcess + if (it.isGoalOnly) 0L else it.category.budgeted.toLong() }

  for (priority in flatMapTo(mutableSetOf()) { it.priorities }.sorted()) {
    val availableAtStart = available
    for (category in this) available -= category.fund(priority, available, availableAtStart)
  }

  fundRemainders(available)
}

// distributeRemainder(). Categories that reach their limit leave more for the others. Returns what
// couldn't be shared out
internal fun List<CategoryTemplates>.fundRemainders(available: Long): Long {
  var left = available
  var sharing = filter { it.hasRemainder }
  while (left > 0 && sharing.isNotEmpty()) {
    val before = left
    val perWeight = left / sharing.sumOf { it.remainderWeight }
    for (category in sharing) left -= category.fundRemainder(left, perWeight)
    if (left == before) break
    sharing = filter { it.hasRemainder }
  }
  return left
}

// Budgeting ahead of a target that hasn't passed yet isn't worth a warning
private fun List<CategoryTemplates>.expiredTargets(
  currentMonth: YearMonth,
): Map<CategoryId, List<Template>> = buildMap {
  for (templates in this@expiredTargets) {
    val targets = templates.expired.filter { it.isExpired(currentMonth) }
    if (targets.isNotEmpty()) put(templates.category.id, targets)
  }
}
