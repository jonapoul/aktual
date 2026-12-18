package aktual.budget.list.vm

import androidx.compose.runtime.Immutable

@Immutable
sealed interface DeletingState {
  value object Inactive : DeletingState

  value class Active(val deletingLocal: Boolean = false, val deletingRemote: Boolean = false) :
    DeletingState
}
