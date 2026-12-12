package aktual.test

import app.cash.burst.TestFunction
import app.cash.burst.TestInterceptor
import app.cash.burst.coroutines.CoroutineTestFunction
import app.cash.burst.coroutines.CoroutineTestInterceptor
import io.ktor.client.engine.mock.MockEngine

class MockEngineInterceptor : TestInterceptor {
  val engine = MockEngine.Queue()

  override fun intercept(testFunction: TestFunction) =
    try {
      testFunction()
    } finally {
      engine.close()
    }
}

class CoMockEngineInterceptor : CoroutineTestInterceptor {
  val engine = MockEngine.Queue()

  override suspend fun intercept(testFunction: CoroutineTestFunction) =
    try {
      testFunction()
    } finally {
      engine.close()
    }
}
