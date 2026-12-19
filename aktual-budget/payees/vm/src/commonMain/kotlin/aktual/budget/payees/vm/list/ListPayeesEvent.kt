package aktual.budget.payees.vm.list

import aktual.budget.payees.domain.PayeeMerge
import androidx.compose.runtime.Immutable

@Immutable
sealed interface ListPayeesEvent {
  @JvmInline value class Deleted(val payee: PayeeItem) : ListPayeesEvent

  value object DeleteFailed : ListPayeesEvent

  value class Merged(val payee: PayeeItem, val target: PayeeItem, val merge: PayeeMerge) :
    ListPayeesEvent

  value object MergeFailed : ListPayeesEvent

  value object RestoreFailed : ListPayeesEvent

  value object UpdateFailed : ListPayeesEvent
}
