package aktual.budget.sync.vm

import aktual.api.model.account.FailureReason
import okio.ByteString

interface FetchKeyResult {
  value class Success(val key: ByteString) : FetchKeyResult

  sealed interface Failure : FetchKeyResult

  value class IOFailure(val message: String) : Failure

  value class ResponseFailure(val reason: FailureReason) : Failure

  value object TestFailure : Failure

  value object UnsupportedKey : Failure
}
