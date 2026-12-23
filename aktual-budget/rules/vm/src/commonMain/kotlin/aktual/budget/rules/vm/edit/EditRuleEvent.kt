package aktual.budget.rules.vm.edit

import kotlin.jvm.JvmInline

sealed interface EditRuleEvent {
  data object DeletedRule : EditRuleEvent

  @JvmInline value class AppliedActions(val count: Int) : EditRuleEvent

  data object ApplyFailed : EditRuleEvent

  data object Saved : EditRuleEvent

  data object Created : EditRuleEvent

  @JvmInline value class SaveFailed(val reason: String) : EditRuleEvent
}
