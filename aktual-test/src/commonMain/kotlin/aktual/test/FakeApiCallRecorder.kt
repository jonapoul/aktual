package aktual.test

import aktual.apilog.ApiCall
import aktual.apilog.ApiCallRecorder

class FakeApiCallRecorder(var enabled: Boolean = true) : ApiCallRecorder {
  val calls = mutableListOf<ApiCall>()

  override suspend fun isEnabled() = enabled

  override fun record(call: ApiCall) {
    calls += call
  }
}
