package aktual.test

import alakazam.kotlin.CoroutineContexts
import kotlin.coroutines.CoroutineContext

class TestCoroutineContexts(context: CoroutineContext) : CoroutineContexts {
  override val main = context
  override val io = context
  override val default = context
  override val unconfined = context
}
