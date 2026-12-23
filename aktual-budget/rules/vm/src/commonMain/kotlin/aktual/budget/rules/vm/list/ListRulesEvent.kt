package aktual.budget.rules.vm.list

import aktual.budget.model.RuleId
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable
sealed interface ListRulesEvent {
  @JvmInline value class Deleted(val id: RuleId) : ListRulesEvent

  data object DeleteFailed : ListRulesEvent

  data object LinkedToSchedule : ListRulesEvent

  data object RestoreFailed : ListRulesEvent
}
