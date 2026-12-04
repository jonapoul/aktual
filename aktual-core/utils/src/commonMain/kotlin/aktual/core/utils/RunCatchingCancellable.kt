package aktual.core.utils

import kotlin.contracts.InvocationKind.AT_MOST_ONCE
import kotlin.contracts.InvocationKind.EXACTLY_ONCE
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException

// Like runCatching, but rethrows CancellationException so coroutine cancellation still propagates
inline fun <T> runCatchingCancellable(
  attempt: () -> T,
  onFailure: (Exception) -> T,
  finally: () -> Unit = {},
): T {
  contract {
    callsInPlace(attempt, AT_MOST_ONCE)
    callsInPlace(onFailure, AT_MOST_ONCE)
    callsInPlace(finally, EXACTLY_ONCE)
  }
  return try {
    attempt()
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    onFailure(e)
  } finally {
    finally()
  }
}
