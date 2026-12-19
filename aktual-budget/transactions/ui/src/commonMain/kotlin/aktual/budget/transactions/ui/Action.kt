package aktual.budget.transactions.ui

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.Condition
import aktual.budget.model.ConditionOp
import aktual.budget.model.TagId
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionsDensity
import aktual.budget.transactions.domain.SavedFilter
import aktual.budget.transactions.vm.AccountOption
import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface Action {
  value object NavBack : Action

  @JvmInline value class EditAccount(val id: AccountId) : Action

  @JvmInline value class SwitchAccount(val id: AccountId) : Action

  value object SwitchToAllAccounts : Action

  value object BankSync : ViewModelAction

  value object DeleteAccount : ViewModelAction

  value class SetDensity(val density: TransactionsDensity) : ViewModelAction

  value class SetAlternateRowColours(val enabled: Boolean) : ViewModelAction

  value class SetExpandSplits(val enabled: Boolean) : ViewModelAction

  value class SetAccountOption(val option: AccountOption, val enabled: Boolean) : ViewModelAction

  value class ToggleSplit(val id: TransactionId) : ViewModelAction

  value class OpenTransaction(val id: TransactionId) : Action

  // Swiped on a row. reconciled asks first, as the editor does
  value class DeleteTransaction(val id: TransactionId, val reconciled: Boolean) : Action

  @JvmInline value class OpenTag(val id: TagId) : Action

  value object CreateTransaction : Action

  @JvmInline value class StartReconciling(val target: Amount) : ViewModelAction

  // Tapped in a row's cleared column while reconciling
  value class ToggleCleared(val id: TransactionId, val cleared: Boolean, val reconciled: Boolean) :
    Action

  value object CreateReconcileAdjustment : Action

  value object FinishReconciling : ViewModelAction

  @JvmInline value class SetQuery(val text: String) : ViewModelAction

  @JvmInline value class AddCondition(val condition: Condition) : ViewModelAction

  value class EditCondition(val index: Int, val condition: Condition) : ViewModelAction

  @JvmInline value class RemoveCondition(val index: Int) : ViewModelAction

  @JvmInline value class SetConditionsOp(val op: ConditionOp) : ViewModelAction

  value object ClearFilters : ViewModelAction

  value object ClearConditions : ViewModelAction

  @JvmInline value class ApplySavedFilter(val filter: SavedFilter) : ViewModelAction

  @JvmInline value class SaveFilter(val name: String) : ViewModelAction

  value object UpdateSavedFilter : ViewModelAction

  @JvmInline value class RenameSavedFilter(val name: String) : ViewModelAction

  value object DeleteSavedFilter : ViewModelAction
}

// Handled by the view model alone
internal sealed interface ViewModelAction : Action
