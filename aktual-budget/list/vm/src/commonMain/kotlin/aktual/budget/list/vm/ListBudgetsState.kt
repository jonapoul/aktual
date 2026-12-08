package aktual.budget.list.vm

import aktual.budget.model.Budget
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface ListBudgetsState {
  /**
   * [budgets] holds every budget, unfiltered. [onDevice] and [onServer] are the ones matching
   * [query], without [lastOpened], which shows in its own card while not searching.
   */
  data class Success(
    val budgets: ImmutableList<Budget>,
    val onDevice: ImmutableList<Budget>,
    val onServer: ImmutableList<Budget>,
    val lastOpened: Budget? = null,
    val query: String = "",
    // Fetching the server's list failed, so these are only the budgets on this device
    val isOffline: Boolean = false,
  ) : ListBudgetsState {
    val canSearch: Boolean
      get() = budgets.size > SEARCH_THRESHOLD
  }

  @JvmInline value class Failure(val reason: String?) : ListBudgetsState

  @JvmInline value class Loading(val numLoadingItems: Int) : ListBudgetsState

  private companion object {
    const val SEARCH_THRESHOLD = 6
  }
}
