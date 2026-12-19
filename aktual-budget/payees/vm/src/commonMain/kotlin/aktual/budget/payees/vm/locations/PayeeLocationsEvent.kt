package aktual.budget.payees.vm.locations

import aktual.budget.model.PayeeLocationId
import androidx.compose.runtime.Immutable

@Immutable
sealed interface PayeeLocationsEvent {
  @JvmInline value class Deleted(val id: PayeeLocationId) : PayeeLocationsEvent

  value object DeleteFailed : PayeeLocationsEvent

  value object RestoreFailed : PayeeLocationsEvent
}
