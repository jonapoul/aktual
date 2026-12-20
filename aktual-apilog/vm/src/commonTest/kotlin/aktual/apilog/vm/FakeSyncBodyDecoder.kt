package aktual.apilog.vm

import aktual.budget.proto.SyncBodyDecoder
import aktual.budget.proto.SyncRequestBody
import aktual.budget.proto.SyncResponseBody
import okio.ByteString

internal class FakeSyncBodyDecoder(
  private val request: SyncRequestBody? = null,
  private val response: SyncResponseBody? = null,
) : SyncBodyDecoder {
  var responseKeyId: String? = null

  override suspend fun request(bytes: ByteString): SyncRequestBody =
    request ?: error("Can't decode")

  override suspend fun response(bytes: ByteString, keyId: String?): SyncResponseBody {
    responseKeyId = keyId
    return response ?: error("Can't decode")
  }
}
