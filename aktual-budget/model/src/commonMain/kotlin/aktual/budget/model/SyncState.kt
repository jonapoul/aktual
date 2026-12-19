package aktual.budget.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface SyncState {
  value object Inactive : SyncState

  value object Syncing : SyncState

  sealed interface Failure : SyncState

  value object NoToken : Failure

  // The server rejected our changes because the device clock is too far ahead of it
  value object ClockDrift : Failure

  // The budget was deleted from the server while open here
  value object FileNotFound : Failure

  value class SyncFailed(val cause: String) : Failure
}
