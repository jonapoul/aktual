package aktual.budget.rules.vm.list

import aktual.budget.model.RuleId
import androidx.compose.runtime.Immutable

@Immutable
sealed interface ListRulesEvent {
  @JvmInline value class Deleted(val id: RuleId) : ListRulesEvent

  value object DeleteFailed : ListRulesEvent

  value object LinkedToSchedule : ListRulesEvent

  value object RestoreFailed : ListRulesEvent
}
