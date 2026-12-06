package aktual.budget.transactions.vm.edit

import aktual.budget.model.PayeeId
import aktual.budget.payees.domain.NearbyPayee
import aktual.budget.payees.domain.PayeeLocations
import aktual.core.model.Coordinates
import aktual.core.utils.LocationProvider
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetCoroutineScope
import aktual.log
import aktual.prefs.SecurityPreferences
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Inject
internal class TransactionLocations(
  private val payeeLocations: PayeeLocations,
  private val locationProvider: LocationProvider,
  private val securityPreferences: SecurityPreferences,
  private val budgetScope: BudgetCoroutineScope,
) {
  val isSupported: Boolean
    get() = locationProvider.isSupported

  fun hasPermission(): Boolean = locationProvider.hasPermission()

  suspend fun currentLocation(): Coordinates? = locationProvider.currentLocation()

  suspend fun nearby(coordinates: Coordinates): List<NearbyPayee> =
    payeeLocations.nearby(coordinates)

  // Returns false if the payee already has a location saved near here
  suspend fun save(payee: PayeeId, coordinates: Coordinates): Boolean {
    if (payeeLocations.hasNearby(payee, coordinates)) return false
    payeeLocations.save(payee, coordinates)
    return true
  }

  // Started in the budget's scope so it can outlive the editor. Null without permission
  fun startAutoLocation(): Deferred<Coordinates?>? =
    if (hasPermission()) budgetScope.async { fetchAutoLocation() } else null

  // Runs in the budget's scope, since the editor closes straight after saving
  fun autoSave(location: Deferred<Coordinates?>, payee: PayeeId) {
    budgetScope.launch {
      runCatchingCancellable(
        attempt = {
          val coordinates = location.await()
          if (coordinates != null) save(payee, coordinates)
        },
        onFailure = { e -> log.w(e) { "Failed auto-saving location of $payee" } },
      )
    }
  }

  private suspend fun fetchAutoLocation(): Coordinates? =
    runCatchingCancellable(
      attempt = {
        if (securityPreferences.autoSavePayeeLocations.get()) {
          locationProvider.currentLocation()
        } else {
          null
        }
      },
      onFailure = { e ->
        log.w(e) { "Failed getting location to auto-save" }
        null
      },
    )
}
