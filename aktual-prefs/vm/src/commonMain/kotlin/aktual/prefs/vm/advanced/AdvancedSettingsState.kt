package aktual.prefs.vm.advanced

import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate

// syncId is null for a budget that isn't on a server. canResetSync is false for one that isn't
// either, and stays true while a reset clears the sync ID
@Immutable
data class AdvancedSettingsState(
  val budgetId: String?,
  val syncId: String?,
  val repair: RepairState,
  val canResetSync: Boolean = false,
  val resetSync: ResetSyncState = Idle,
)

@Immutable
sealed interface ResetSyncState {
  data object Idle : ResetSyncState

  data object Confirming : ResetSyncState

  data object Running : ResetSyncState

  // droppedMessages is true when changes from other devices that couldn't be applied were lost
  @JvmInline value class Done(val droppedMessages: Boolean) : ResetSyncState

  @JvmInline value class Failed(val error: ResetSyncError) : ResetSyncState
}

@Immutable
sealed interface ResetSyncError {
  data object NotLoggedIn : ResetSyncError

  // Only the budget's owner or a server admin can reset it
  data object NotAllowed : ResetSyncError

  data object Unreachable : ResetSyncError

  // The server has a newer encryption key than this device
  data object FileHasNewKey : ResetSyncError

  // The sync history is already gone, so the reset needs running again
  data object UploadFailed : ResetSyncError

  @JvmInline value class Other(val reason: String) : ResetSyncError
}

@Immutable
sealed interface RepairState {
  data object Idle : RepairState

  data object Running : RepairState

  data object Failed : RepairState

  data class Done(
    val blankPayees: Int,
    val cleared: Int,
    val deleted: Int,
    val transfers: Int,
    val nonParentErrors: Int,
    val categorisedParents: Int,
    val mismatchedSplits: ImmutableList<LocalDate>,
  ) : RepairState {
    val isEmpty: Boolean
      get() =
        blankPayees == 0 &&
          cleared == 0 &&
          deleted == 0 &&
          transfers == 0 &&
          nonParentErrors == 0 &&
          categorisedParents == 0 &&
          mismatchedSplits.isEmpty()
  }
}
