package aktual.budget.model

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

/**
 * What happened in past syncs of the open budget. Kept apart from [SyncState], which goes back to
 * [SyncState.Inactive] soon after a sync fails.
 */
@Immutable
data class SyncHistory(val lastSuccess: Instant? = null, val lastFailure: SyncFailure? = null)

@Immutable value class SyncFailure(val reason: SyncState.Failure, val time: Instant)
