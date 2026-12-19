package aktual.budget.sync.vm

import aktual.core.model.Bytes
import aktual.core.model.Percent
import androidx.compose.runtime.Immutable

@Immutable
sealed interface SyncStepState {
  value object NotStarted : SyncStepState

  sealed interface InProgress : SyncStepState

  value object IndefiniteProgress : InProgress

  value class DefiniteProgress(val read: Bytes, val total: Bytes) : InProgress {
    val progress: Percent
      get() = Percent(read.numBytes, total.numBytes)
  }

  sealed interface Stopped : SyncStepState

  value class Failed(val moreInfo: String) : Stopped

  value object NeedsPassword : Stopped

  value object Succeeded : Stopped
}
