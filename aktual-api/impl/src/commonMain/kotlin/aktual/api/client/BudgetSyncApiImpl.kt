package aktual.api.client

import aktual.api.model.account.FailureReason
import aktual.api.model.sync.EncryptMeta
import aktual.api.model.sync.GetUserKeyRequest
import aktual.api.model.sync.ResetUserFileRequest
import aktual.api.model.sync.UpdateUserFileNameRequest
import aktual.api.model.sync.UploadUserFileResponse
import aktual.api.model.sync.UserKeyIdResponse
import aktual.budget.model.BudgetId
import aktual.budget.model.SyncResponse
import aktual.budget.proto.SyncResponseDecoder
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.model.AktualJson
import aktual.core.model.BudgetServer
import aktual.core.model.KeyId
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesBinding
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.ByteString
import okio.ByteString.Companion.toByteString

@ContributesBinding(BudgetScope::class)
class BudgetSyncApiImpl
internal constructor(
  @param:AktualClient private val client: HttpClient,
  private val server: BudgetServer,
  private val prefs: BudgetLocalPreferences,
  private val decoder: SyncResponseDecoder,
) : BudgetSyncApi {
  override suspend fun syncBudget(requestBody: ByteString): SyncResponse {
    val remote = remote()
    val response =
      try {
        client.post {
          url(remote.url, "/sync/sync")
          header(AktualHeaders.TOKEN, remote.token.value)
          setBody(requestBody.toByteArray())

          // Required by the Actual sync server's express.raw() middleware.
          // See packages/sync-server/src/app-sync.ts
          contentType(ContentType("application", "actual-sync"))
        }
      } catch (e: ClientRequestException) {
        if (e.response.status == BadRequest) {
          throw SyncRejectedException(FailureReason(e.response.bodyAsText()), e)
        }
        throw e
      }

    // Streaming wouldn't save memory: Ktor has already saved the whole body by now, and decoding
    // the protobuf needs all of it
    return decoder(bytes = response.bodyAsBytes().toByteString(), metadata = prefs.value)
  }

  override suspend fun renameBudget(id: BudgetId, name: String) {
    val remote = remote()
    client.post {
      url(remote.url, "/sync/update-user-filename")
      jsonContentType()
      setBody(UpdateUserFileNameRequest(id, name, remote.token))
    }
  }

  override suspend fun uploadBudget(
    id: BudgetId,
    name: String,
    groupId: String?,
    zip: ByteArray,
    meta: EncryptMeta?,
  ): String {
    val remote = remote()
    val response =
      try {
        client.post {
          url(remote.url, "/sync/upload-user-file")
          header(AktualHeaders.TOKEN, remote.token.value)
          header(AktualHeaders.FILE_ID, id)
          header(AktualHeaders.NAME, name.encodeURLParameter())
          header(AktualHeaders.FORMAT, SYNC_FORMAT)
          groupId?.let { header(AktualHeaders.GROUP_ID, it) }
          meta?.let { header(AktualHeaders.ENCRYPT_META, AktualJson.encodeToString(it)) }
          contentType(ContentType("application", "encrypted-file"))
          setBody(zip)
        }
      } catch (e: ClientRequestException) {
        throw UploadRejectedException(failureReason(e.response), e)
      }
    return response.body<UploadUserFileResponse>().groupId
  }

  override suspend fun fetchKeyId(id: BudgetId): KeyId? {
    val remote = remote()
    return client
      .post {
        url(remote.url, "/sync/user-get-key")
        jsonContentType()
        setBody(GetUserKeyRequest(id, remote.token))
      }
      .body<UserKeyIdResponse>()
      .data
      .id
  }

  override suspend fun resetBudget(id: BudgetId) {
    val remote = remote()
    try {
      client.post {
        url(remote.url, "/sync/reset-user-file")
        jsonContentType()
        setBody(ResetUserFileRequest(id, remote.token))
      }
    } catch (e: ClientRequestException) {
      throw ResetRejectedException(failureReason(e.response), e)
    }
  }

  // Session errors come as JSON with a reason, file errors as plain text
  private suspend fun failureReason(response: HttpResponse): FailureReason {
    val text = response.bodyAsText()
    // SerializationException and the JsonElement casts both throw IllegalArgumentException
    val reason =
      try {
        AktualJson.parseToJsonElement(text).jsonObject["reason"]?.jsonPrimitive?.content
      } catch (_: IllegalArgumentException) {
        null
      }
    return FailureReason(reason ?: text.trim())
  }

  private fun remote(): BudgetServer.Remote =
    checkNotNull(server as? Remote) { "No server to sync with" }

  private companion object {
    const val SYNC_FORMAT = "2"
  }
}
