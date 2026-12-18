package aktual.budget.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface SyncState {
  data object Inactive : SyncState

  data object Syncing : SyncState

  sealed interface Failure : SyncState

  data object NoToken : Failure

  // The server rejected our changes because the device clock is too far ahead of it
  data object ClockDrift : Failure

  // The budget was deleted from the server while open here
  data object FileNotFound : Failure

  value class SyncFailed(val cause: String) : Failure
}
