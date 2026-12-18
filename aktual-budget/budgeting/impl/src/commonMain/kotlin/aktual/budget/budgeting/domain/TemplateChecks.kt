package aktual.budget.budgeting.domain

import aktual.budget.model.Field
import aktual.budget.model.RuleAction
import aktual.budget.model.Template
import kotlinx.datetime.YearMonth

// packages/loot-core/src/server/budget/category-template-context.ts init(). Unlike upstream, lines
// that can't be read are errors too. Skipping them would budget the category without them
internal fun List<Template>.findError(month: BudgetMonth, schedules: ScheduleData): TemplateError? =
  firstNotNullOfOrNull { it.findError(month.categories, schedules) } ?: findConflict(month.month)

private fun Template.findError(
  categories: List<CategoryMonth>,
  schedules: ScheduleData,
): TemplateError? =
  when (this) {
    is Invalid -> TemplateError.Unreadable(line, error)
    is Unknown -> Unsupported
    is Schedule -> findError(schedules)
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

// checkByAndSchedule() in packages/loot-core/src/server/budget/category-template-context.ts
private fun Template.Schedule.findError(schedules: ScheduleData): TemplateError? {
  val name = name?.trim() ?: scheduleId?.value.orEmpty()
  val schedule = schedules.schedule(this) ?: return TemplateError.UnknownSchedule(name)
  return if (schedule.actions.any { it.isUnsupported() }) {
    TemplateError.UnsupportedScheduleRule(schedule.name ?: name)
  } else {
    null
  }
}

// The rules engine skips formulas and templates, which would budget the wrong amount when they set
// the amount, a split's amount or a split's category
private fun RuleAction.isUnsupported(): Boolean {
  val options = options ?: return false
  val isWorkedOut = !options.formula.isNullOrEmpty() || !options.template.isNullOrEmpty()
  return options.method == Formula || isWorkedOut && (field == Field.Amount || field == Category)
}

private fun Template.Limit?.findError(): TemplateError? =
  if (this != null && period == Weekly && start == null) {
    WeeklyLimitWithoutStart
  } else {
    null
  }

private fun List<Template>.findConflict(month: YearMonth): TemplateError? {
  val priorities =
    filterIsInstance<Template.Prioritised>()
      .filter { it is By || it is Schedule }
      .mapTo(mutableSetOf()) { it.priority }
  return when {
    priorities.size > 1 -> TemplateError.DifferentPriorities(priorities.min())
    count { it.limit() != null } > 1 -> MultipleLimits
    count { it is Spend && !it.isExpired(month) } > 1 -> MultipleSpends
    count { it is LongTermGoal } > 1 -> MultipleGoals
    else -> null
  }
}
