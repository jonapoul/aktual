package aktual.budget.budgeting.vm

import aktual.budget.budgeting.domain.TemplateOutcome
import aktual.budget.budgeting.domain.TemplateRunner
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.YearMonth

// Returns [outcome] from every call and records them as the method name and its arguments
internal class FakeTemplateRunner : TemplateRunner {
  val enabled = MutableStateFlow(false)
  var outcome: TemplateOutcome = Passed
  val calls = mutableListOf<List<Any?>>()

  override fun observeEnabled() = enabled

  override suspend fun check(month: YearMonth) = record("check", month)

  override suspend fun applyMonth(month: YearMonth, overwrite: Boolean) =
    record("applyMonth", month, overwrite)

  override suspend fun applyCategory(month: YearMonth, category: CategoryId) =
    record("applyCategory", month, category)

  override suspend fun applyGroup(month: YearMonth, group: CategoryGroupId) =
    record("applyGroup", month, group)

  fun enable() = enabled.update { true }

  private fun record(vararg call: Any?): TemplateOutcome {
    calls += call.toList()
    return outcome
  }
}
