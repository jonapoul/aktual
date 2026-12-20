package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiMessage
import aktual.budget.proto.SyncBodyMessage
import aktual.budget.proto.SyncRequestBody
import aktual.budget.proto.SyncResponseBody
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.encodeUtf8

class SyncBodyTextsTest {
  private val request =
    SyncRequestBody(
      fileId = "file",
      groupId = "group",
      keyId = "key",
      since = "2026-12-20T12:00:00.000Z-0000-0000000000000000",
      messages =
        listOf(
          SyncBodyMessage.Plain("t1", "transactions", "row-1", "amount", "N:-2500"),
          SyncBodyMessage.Encrypted("t2", size = 120),
        ),
    )

  private val response = SyncResponseBody(merkle = "{}", messages = emptyList())

  @Test
  fun `Request text`() {
    assertThat(request.toText())
      .isEqualTo(
        """
        File ID: file
        Group ID: group
        Key ID: key
        Since: 2026-12-20T12:00:00.000Z-0000-0000000000000000
        Messages: 2

        t1
          dataset: transactions
          row: row-1
          column: amount
          value: N:-2500

        t2
          encrypted, 120 B
        """
          .trimIndent(),
      )
  }

  @Test
  fun `Response text`() {
    assertThat(response.toText()).isEqualTo("Merkle: {}\nMessages: 0")
  }

  @Test
  fun `Decodes sync calls and passes the request key to the response`() = runTest {
    val decoder = FakeSyncBodyDecoder(request, response)
    val texts = decoder.texts(syncCall())
    assertThat(texts).isEqualTo(SyncBodyTexts(request.toText(), response.toText()))
    assertThat(decoder.responseKeyId).isEqualTo("key")
  }

  @Test
  fun `Skips other endpoints, truncated bodies and bodies that don't decode`() = runTest {
    val decoder = FakeSyncBodyDecoder(request, response)
    assertThat(decoder.texts(apiCall())).isEqualTo(SyncBodyTexts(null, null))

    val truncated = syncCall(truncated = true)
    assertThat(decoder.texts(truncated)).isEqualTo(SyncBodyTexts(null, null))

    assertThat(FakeSyncBodyDecoder().texts(syncCall())).isEqualTo(SyncBodyTexts(null, null))
  }

  private fun syncCall(truncated: Boolean = false) =
    apiCall(
      url = "https://example.com/sync/sync",
      request = syncMessage(truncated),
      response = syncMessage(truncated),
    )

  private fun syncMessage(truncated: Boolean) =
    ApiMessage(
      headers = emptyList(),
      contentType = "application/actual-sync",
      body = ApiBody("proto".encodeUtf8(), size = 5, truncated = truncated),
    )
}
