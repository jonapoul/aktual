package aktual.budget.rules.vm.list

import aktual.budget.rules.domain.Rule
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface ListRulesState {
  data object Loading : ListRulesState

  @JvmInline value class Failure(val cause: String?) : ListRulesState

  data object Empty : ListRulesState

  data class Success(val rules: ImmutableList<Rule>, val query: String = "") : ListRulesState
}
