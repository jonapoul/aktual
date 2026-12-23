package aktual.budget.list.ui

import aktual.budget.list.vm.NewBudgetForm
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable
internal sealed interface CreateBudgetAction {
  data object NavigateBack : CreateBudgetAction

  data object Create : CreateBudgetAction

  data object OpenCreated : CreateBudgetAction

  @JvmInline value class SetForm(val form: NewBudgetForm) : CreateBudgetAction
}
