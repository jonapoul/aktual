package aktual.budget.list.vm

import aktual.api.model.account.FailureReason
import aktual.api.model.sync.UserFile
import kotlinx.collections.immutable.ImmutableList

sealed interface FetchBudgetsResult {
  value class Success(val userFiles: ImmutableList<UserFile>) : FetchBudgetsResult

  sealed interface Failure : FetchBudgetsResult {
    val reason: String?
  }

  value class FailureResponse(val failureReason: FailureReason) : Failure {
    override val reason: String
      get() = failureReason.reason
  }

  value class InvalidResponse(override val reason: String) : Failure

  value class NetworkFailure(override val reason: String) : Failure

  value class OtherFailure(override val reason: String) : Failure
}
