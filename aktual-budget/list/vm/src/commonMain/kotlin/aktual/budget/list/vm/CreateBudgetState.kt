package aktual.budget.list.vm

import aktual.budget.model.BudgetId
import aktual.budget.utils.UploadResult
import androidx.compose.runtime.Immutable

@Immutable
sealed interface CreateBudgetState {
  value object Idle : CreateBudgetState

  value object Creating : CreateBudgetState

  value object Failed : CreateBudgetState

  // Created and opened, but only on this device
  value class UploadFailed(val id: BudgetId, val failure: UploadResult.Failure) : CreateBudgetState
}
