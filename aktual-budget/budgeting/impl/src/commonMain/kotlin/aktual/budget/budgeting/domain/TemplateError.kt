package aktual.budget.budgeting.domain

import aktual.budget.model.Template
import kotlinx.datetime.YearMonth

// Any of these stops the whole run, so a month is never half budgeted
internal sealed interface TemplateError {
  data class Unreadable(val line: String, val reason: String) : TemplateError

  // From a newer upstream version
  data object Unsupported : TemplateError

  data object SchedulesUnsupported : TemplateError

  data object InvalidInterval : TemplateError

  data class DifferentPriorities(val lowest: Int) : TemplateError

  data class UnknownIncomeCategory(val category: String) : TemplateError

  data object MultipleLimits : TemplateError

  data object WeeklyLimitWithoutStart : TemplateError

  data object MultipleSpends : TemplateError

  data object MultipleGoals : TemplateError
}

// packages/loot-core/src/server/budget/category-template-context.ts init(). Unlike upstream, lines
// that can't be read are errors too. Skipping them would budget the category without them
internal fun List<Template>.findError(month: BudgetMonth): TemplateError? =
  firstNotNullOfOrNull { it.findError(month.categories) } ?: findConflict(month.month)

private fun Template.findError(categories: List<CategoryMonth>): TemplateError? =
  when (this) {
    is Invalid -> TemplateError.Unreadable(line, error)
    is Unknown -> Unsupported
    is Schedule -> SchedulesUnsupported
    is Periodic -> if (period.amount < 1) InvalidInterval else limit.findError()
    is Percentage -> {
      val isKnown = isAllIncome || isAvailableFunds || findSource(categories) != null
      if (isKnown) null else TemplateError.UnknownIncomeCategory(category)
    }
    is Simple -> limit.findError()
    is Remainder -> limit.findError()
    is Cap -> toLimit().findError()
    is By,
    is Spend,
    is Average,
    is WeeklyAverage,
    is Copy,
    is Refill,
    is LongTermGoal -> null
  }

private fun Template.Limit?.findError(): TemplateError? =
  if (this != null && period == Weekly && start == null) {
    WeeklyLimitWithoutStart
  } else {
    null
  }

private fun List<Template>.findConflict(month: YearMonth): TemplateError? {
  val priorities = mapNotNull { (it as? By)?.priority }.toSet()
  return when {
    priorities.size > 1 -> TemplateError.DifferentPriorities(priorities.min())
    count { it.limit() != null } > 1 -> MultipleLimits
    count { it is Spend && !it.isExpired(month) } > 1 -> MultipleSpends
    count { it is LongTermGoal } > 1 -> MultipleGoals
    else -> null
  }
}
