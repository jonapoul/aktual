package aktual.budget.payees.vm.locations

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface SearchPayeeLocationsState {
  value object NoQuery : SearchPayeeLocationsState

  value object Loading : SearchPayeeLocationsState

  value object NoResults : SearchPayeeLocationsState

  @JvmInline value class Failure(val cause: String?) : SearchPayeeLocationsState

  value class Results(val query: String, val locations: ImmutableList<PayeeLocationItem>) :
    SearchPayeeLocationsState
}
