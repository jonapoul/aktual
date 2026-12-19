package aktual.budget.payees.vm.locations

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface ListPayeeLocationsState {
  value object Loading : ListPayeeLocationsState

  value object Empty : ListPayeeLocationsState

  @JvmInline value class Failure(val cause: String?) : ListPayeeLocationsState

  @JvmInline
  value class Success(val locations: ImmutableList<PayeeLocationItem>) : ListPayeeLocationsState
}
