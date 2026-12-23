package aktual.budget.payees.ui.list

import aktual.budget.model.PayeeId
import aktual.budget.payees.vm.list.PayeeItem
import kotlin.jvm.JvmInline

internal sealed interface ListPayeesAction

internal data object Retry : ListPayeesAction

internal data object OpenSearch : ListPayeesAction

internal data object CloseSearch : ListPayeesAction

@JvmInline internal value class SetQuery(val query: String) : ListPayeesAction

internal data object ToggleUnusedOnly : ListPayeesAction

internal data object OpenCategoryLearning : ListPayeesAction

internal data object OpenLocations : ListPayeesAction

@JvmInline internal value class SetLearningEnabled(val enabled: Boolean) : ListPayeesAction

@JvmInline internal value class OpenPayee(val id: PayeeId) : ListPayeesAction

@JvmInline internal value class OpenRules(val payee: PayeeItem) : ListPayeesAction

@JvmInline internal value class Delete(val payee: PayeeItem) : ListPayeesAction

// Picks the payee to merge into
@JvmInline internal value class StartMerge(val payee: PayeeItem) : ListPayeesAction

internal data class Merge(val payee: PayeeItem, val into: PayeeItem) : ListPayeesAction

@JvmInline internal value class ToggleFavorite(val payee: PayeeItem) : ListPayeesAction
