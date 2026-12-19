package aktual.budget.rules.vm.edit

sealed interface EditRuleEvent {
  value object DeletedRule : EditRuleEvent

  @JvmInline value class AppliedActions(val count: Int) : EditRuleEvent

  value object ApplyFailed : EditRuleEvent

  value object Saved : EditRuleEvent

  value object Created : EditRuleEvent

  @JvmInline value class SaveFailed(val reason: String) : EditRuleEvent
}
