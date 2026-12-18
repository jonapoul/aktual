package aktual.budget.budgeting.domain

import kotlin.jvm.JvmInline

// Any of these stops the whole run, so a month is never half budgeted
sealed interface TemplateError {
  value class Unreadable(val line: String, val reason: String) : TemplateError

  // From a newer upstream version
  data object Unsupported : TemplateError

  @JvmInline value class UnknownSchedule(val schedule: String) : TemplateError

  // Its rule works out the amount with a formula or template, which aren't supported yet
  @JvmInline value class UnsupportedScheduleRule(val schedule: String) : TemplateError

  data object InvalidInterval : TemplateError

  value class DifferentPriorities(val lowest: Int) : TemplateError

  value class UnknownIncomeCategory(val category: String) : TemplateError

  data object MultipleLimits : TemplateError

  data object WeeklyLimitWithoutStart : TemplateError

  data object MultipleSpends : TemplateError

  data object MultipleGoals : TemplateError
}
