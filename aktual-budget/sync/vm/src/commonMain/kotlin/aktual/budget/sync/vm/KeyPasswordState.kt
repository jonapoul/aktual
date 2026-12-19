package aktual.budget.sync.vm

import aktual.core.model.Password
import androidx.compose.runtime.Immutable

@Immutable
sealed interface KeyPasswordState {
  value class Active(val input: Password, val isWrong: Boolean = false) : KeyPasswordState

  value object Inactive : KeyPasswordState
}
