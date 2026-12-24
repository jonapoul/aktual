package aktual.test

import aktual.app.ios.AktualIosViewModel
import dev.zacsweers.metro.createDynamicGraph
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import platform.CoreFoundation.CFRunLoopRunInMode
import platform.CoreFoundation.kCFRunLoopDefaultMode

class IosViewModelSmokeTest : ViewModelSmokeTest<TestIosAppGraph>() {
  override fun buildGraph(): TestIosAppGraph =
    createDynamicGraph<TestIosAppGraph>(
      TestAppDirectoryContainer(rootDir),
      TestBudgetFilesContainer(rootDir),
    )

  // Wait for in-flight DB queries to finish, otherwise they fail once the graph closes and the temp
  // dir is deleted, and the exception gets reported against whichever test runs next. Tests run on
  // the main thread, which the scope needs to finish, so keep its run loop going instead of
  // blocking
  @OptIn(ExperimentalForeignApi::class)
  override fun cancelViewModelScope(scope: CoroutineScope) {
    scope.cancel()
    val job = scope.coroutineContext.job
    val start = TimeSource.Monotonic.markNow()
    while (!job.isCompleted) {
      check(start.elapsedNow() < CANCEL_TIMEOUT) { "View model still running after cancelling it" }
      CFRunLoopRunInMode(kCFRunLoopDefaultMode, RUN_LOOP_SECONDS, returnAfterSourceHandled = true)
    }
  }

  @Test fun root() = testVm<AktualIosViewModel>()

  private companion object {
    val CANCEL_TIMEOUT = 10.seconds
    const val RUN_LOOP_SECONDS = 0.01
  }
}
