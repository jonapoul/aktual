package aktual.budget.rules.ui.edit

import aktual.budget.model.Condition
import aktual.budget.model.ConditionOp
import aktual.budget.model.RuleAction
import aktual.budget.model.RuleStage
import aktual.budget.model.ScheduleId
import aktual.budget.model.TransactionId
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface EditRuleAction

internal value object NavBack : EditRuleAction

@JvmInline internal value class OpenSchedule(val id: ScheduleId) : EditRuleAction

@Immutable internal sealed interface ViewModelAction : EditRuleAction

internal value object Delete : ViewModelAction

internal value object Save : ViewModelAction

internal value object Revert : ViewModelAction

@JvmInline internal value class SetStage(val value: RuleStage) : ViewModelAction

@JvmInline internal value class SetConditionsOp(val value: ConditionOp) : ViewModelAction

internal value class SetCondition(val key: Long, val condition: Condition) : ViewModelAction

@JvmInline internal value class AddCondition(val condition: Condition) : ViewModelAction

@JvmInline internal value class RemoveCondition(val key: Long) : ViewModelAction

internal value class SetAction(val key: Long, val action: RuleAction) : ViewModelAction

@JvmInline internal value class AddAction(val action: RuleAction) : ViewModelAction

@JvmInline internal value class RemoveAction(val key: Long) : ViewModelAction

internal value object AddSplit : ViewModelAction

@JvmInline internal value class RemoveSplit(val splitIndex: Int) : ViewModelAction

internal value object ApplyActions : ViewModelAction

@JvmInline internal value class ToggleMatch(val id: TransactionId) : ViewModelAction

internal value object ToggleAllMatches : ViewModelAction
