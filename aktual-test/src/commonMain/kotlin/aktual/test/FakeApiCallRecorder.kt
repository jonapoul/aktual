package aktual.test

import aktual.apilog.ApiCall
import aktual.apilog.ApiCallRecorder

class FakeApiCallRecorder(var enabled: Boolean = true, var syncData: Boolean = false) :
  ApiCallRecorder {
  val calls = mutableListOf<ApiCall>()

  override suspend fun isEnabled() = enabled

  override suspend fun recordsSyncData() = syncData

  override fun record(call: ApiCall) {
    calls += call
  }
}
