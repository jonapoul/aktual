package aktual.core.utils

import kotlin.coroutines.CoroutineContext

interface CoroutineContexts {
  val main: CoroutineContext
  val io: CoroutineContext
  val default: CoroutineContext
  val unconfined: CoroutineContext
}
