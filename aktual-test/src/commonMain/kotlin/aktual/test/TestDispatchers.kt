package aktual.test

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

val TestScope.standardDispatcher: TestDispatcher
  get() = StandardTestDispatcher(testScheduler)

val TestScope.unconfinedDispatcher: TestDispatcher
  get() = UnconfinedTestDispatcher(testScheduler)
