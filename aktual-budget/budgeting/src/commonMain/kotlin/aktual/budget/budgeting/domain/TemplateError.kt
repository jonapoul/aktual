package aktual.budget.budgeting.domain

// Any of these stops the whole run, so a month is never half budgeted
sealed interface TemplateError {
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
