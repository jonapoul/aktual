package aktual.budget.payees.vm.edit

import aktual.budget.model.PayeeLocationId
import kotlin.jvm.JvmInline

sealed interface EditPayeeEvent {
  data object FinishedSaving : EditPayeeEvent

  @JvmInline value class LocationDeleted(val id: PayeeLocationId) : EditPayeeEvent

  data object LocationDeleteFailed : EditPayeeEvent

  data object LocationRestoreFailed : EditPayeeEvent
}
