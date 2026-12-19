package aktual.budget.sync.vm

import aktual.core.model.Bytes
import okio.Path

sealed interface DownloadState {
  val total: Bytes

  value class InProgress(val read: Bytes, override val total: Bytes) : DownloadState

  value class Done(override val total: Bytes, val path: Path) : DownloadState

  sealed interface Failure : DownloadState {
    val message: String

    value class IO(override val message: String, override val total: Bytes) : Failure

    value class Http(val code: Int, override val message: String, override val total: Bytes) :
      Failure

    value class Other(override val message: String, override val total: Bytes) : Failure
  }
}
