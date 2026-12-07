package aktual.core.utils

import kotlin.coroutines.cancellation.CancellationException

suspend inline fun <T> runSuspendCatching(block: suspend () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Result.failure(e)
  }

inline fun <T> Result<T>.finally(block: () -> Unit) = onSuccess { block() }.onFailure { block() }
