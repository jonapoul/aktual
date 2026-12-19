package aktual.budget.payees.ui.edit

import aktual.budget.model.PayeeLocationId
import aktual.budget.payees.vm.list.PayeeItem
import aktual.core.model.Coordinates
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface EditPayeeAction

internal value object NavigateBack : EditPayeeAction

internal value object SavePayee : EditPayeeAction

internal value object RevertPayee : EditPayeeAction

internal value object DismissSaveError : EditPayeeAction

@JvmInline internal value class SetName(val name: String) : EditPayeeAction

@JvmInline internal value class SetFavorite(val isFavorite: Boolean) : EditPayeeAction

@JvmInline internal value class SetLearnCategories(val learn: Boolean) : EditPayeeAction

@JvmInline internal value class OpenRules(val payee: PayeeItem) : EditPayeeAction

@JvmInline internal value class OpenLocation(val coordinates: Coordinates) : EditPayeeAction

@JvmInline internal value class DeleteLocation(val id: PayeeLocationId) : EditPayeeAction

@JvmInline internal value class RequestAddress(val coordinates: Coordinates) : EditPayeeAction

// title is the payee's name as shown, for the transactions screen's top bar
@JvmInline internal value class OpenTransactions(val title: String) : EditPayeeAction
