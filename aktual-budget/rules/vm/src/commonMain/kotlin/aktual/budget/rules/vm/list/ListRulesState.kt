package aktual.budget.rules.vm.list

import aktual.budget.rules.domain.Rule
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface ListRulesState {
  value object Loading : ListRulesState

  @JvmInline value class Failure(val cause: String?) : ListRulesState

  value object Empty : ListRulesState

  value class Success(val rules: ImmutableList<Rule>, val query: String = "") : ListRulesState
}
