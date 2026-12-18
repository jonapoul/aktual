package aktual.budget.payees.vm.edit

import aktual.budget.model.PayeeLocationId

sealed interface EditPayeeEvent {
  value object FinishedSaving : EditPayeeEvent

  @JvmInline value class LocationDeleted(val id: PayeeLocationId) : EditPayeeEvent

  value object LocationDeleteFailed : EditPayeeEvent

  value object LocationRestoreFailed : EditPayeeEvent
}
