package aktual.core.utils

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

fun interface LoopController {
  fun shouldLoop(): Boolean
}

object InfiniteLoopController : LoopController {
  override fun shouldLoop(): Boolean = true
}

fun CoroutineScope.launchInfiniteLoop(
  loopController: LoopController = InfiniteLoopController,
  call: suspend () -> Unit,
): Job = launchInfiniteLoop(EmptyCoroutineContext, loopController, call)

fun CoroutineScope.launchInfiniteLoop(
  context: CoroutineContext,
  loopController: LoopController = InfiniteLoopController,
  onEachLoop: suspend () -> Unit,
): Job =
  launch(context) {
    while (loopController.shouldLoop()) onEachLoop()
  }
