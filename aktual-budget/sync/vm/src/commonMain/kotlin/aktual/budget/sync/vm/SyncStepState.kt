package aktual.budget.sync.vm

import aktual.core.model.Bytes
import aktual.core.model.Percent
import androidx.compose.runtime.Immutable

@Immutable
sealed interface SyncStepState {
  data object NotStarted : SyncStepState

  sealed interface InProgress : SyncStepState

  data object IndefiniteProgress : InProgress

  value class DefiniteProgress(val read: Bytes, val total: Bytes) : InProgress {
    val progress: Percent
      get() = Percent(read.numBytes, total.numBytes)
  }

  sealed interface Stopped : SyncStepState

  value class Failed(val moreInfo: String) : Stopped

  data object NeedsPassword : Stopped

  data object Succeeded : Stopped
}
