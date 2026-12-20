package aktual.budget.proto

import aktual.budget.encryption.BufferDecrypterImpl
import aktual.budget.model.DbMetadata
import aktual.budget.model.Message
import aktual.budget.model.MessageEnvelope
import aktual.budget.model.MessageValue.Number as MsgNum
import aktual.budget.model.MessageValue.String as MsgStr
import aktual.budget.model.SyncResponse
import aktual.budget.model.Timestamp
import aktual.core.model.base64
import aktual.core.utils.EncryptionKeys
import aktual.test.RESOURCES_DIR
import aktual.test.TestCoroutineContexts
import aktual.test.isEqualToList
import assertk.assertThat
import assertk.assertions.extracting
import assertk.assertions.hasLength
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import okio.Buffer
import okio.ByteString.Companion.decodeBase64
import okio.buffer
import okio.source

class SyncResponseDecoderTest {
  private lateinit var metadata: DbMetadata
  private lateinit var decoder: SyncResponseDecoder

  @BeforeTest
  fun before() {
    metadata = DbMetadata()
  }

  @Test
  fun `Read big response with no changes`() = runTest {
    val response = readResponse("proto-response-no-changes-big.txt")
    assertThat(response.messages).isEmpty()
    assertThat(response.merkle).hasLength(38_162)
  }

  @Test
  fun `Read small response with no changes`() = runTest {
    val response = readResponse("proto-response-no-changes-small.txt")
    assertThat(response.messages).isEmpty()
    assertThat(response.merkle).hasLength(2)
  }

  @Test
  fun `Read big response with one addition`() = runTest {
    val response = readResponse("proto-response-added-big.txt")
    assertThat(response.merkle).hasLength(38_130)
    assertThat(response.messages).hasSize(9)
    val dataset = "transactions"
    val row = "b5d4b867-78ed-436b-afcf-29ed8f26b59a"
    val time = Timestamp.parse("2025-12-13T09:16:48.546Z-0000-8b2714dc84c02f41")
    assertThat(response.messages)
      .extracting(MessageEnvelope::content)
      .isEqualToList(
        Message(dataset, row, "acct", time(0), MsgStr("e0f919d2-7e0c-4d32-801c-9f907de3b65c")),
        Message(dataset, row, "category", time(1), MsgStr("711b4c36-86f5-4206-a815-01bfa83cc5b0")),
        Message(dataset, row, "cleared", time(2), MsgNum(0)),
        Message(dataset, row, "amount", time(3), MsgNum(-12_345)),
        Message(
          dataset,
          row,
          "description",
          time(4),
          MsgStr("8843776a-7041-4e04-9908-110053214806"),
        ),
        Message(dataset, row, "notes", time(5), MsgStr("sagese")),
        Message(dataset, row, "date", time(6), MsgNum(20_251_213)),
        Message(dataset, row, "sort_order", time(7), MsgNum(1_765_617_408_523)),
        Message(dataset, row, "reconciled", time(8), MsgNum(0)),
      )
  }

  @Test
  fun `Read small response with one addition`() = runTest {
    val response = readResponse("proto-response-added-small.txt")
    val dataset = "transactions"
    val row = "dbad3b3c-df72-4469-a083-4b3e606ad30d"
    assertThat(response.merkle).hasLength(403)
    val time = Timestamp.parse("2025-12-13T12:10:06.813Z-0000-b32f9550ad92ec07")
    assertThat(response.messages)
      .extracting(MessageEnvelope::content)
      .isEqualToList(
        Message(dataset, row, "acct", time(0), MsgStr("e0f919d2-7e0c-4d32-801c-9f907de3b65c")),
        Message(dataset, row, "category", time(1), MsgStr("711b4c36-86f5-4206-a815-01bfa83cc5b0")),
        Message(dataset, row, "cleared", time(2), MsgNum(1)),
        Message(dataset, row, "amount", time(3), MsgNum(-12_345)),
        Message(
          dataset,
          row,
          "description",
          time(4),
          MsgStr("8843776a-7041-4e04-9908-110053214806"),
        ),
        Message(dataset, row, "notes", time(5), MsgStr("Notes go here")),
        Message(dataset, row, "date", time(6), MsgNum(20_251_213)),
        Message(dataset, row, "sort_order", time(7), MsgNum(1_765_627_806_804)),
        Message(dataset, row, "reconciled", time(8), MsgNum(0)),
      )
  }

  @Test
  fun `Read big response with one deletion`() = runTest {
    val response = readResponse("proto-response-deleted-big.txt")
    assertThat(response.merkle).hasLength(38_162)
    val timestamp = Timestamp.parse("2025-12-13T09:17:39.190Z-0000-8b2714dc84c02f41")
    assertThat(response.messages)
      .isEqualToList(
        MessageEnvelope(
          timestamp = timestamp,
          isEncrypted = true,
          content =
            Message(
              dataset = "transactions",
              row = "b5d4b867-78ed-436b-afcf-29ed8f26b59a",
              column = "tombstone",
              timestamp = timestamp,
              value = MsgNum(1),
            ),
        ),
      )
  }

  @Test
  fun `Read small response with one deletion`() = runTest {
    val response = readResponse("proto-response-deleted-small.txt")
    assertThat(response.merkle).hasLength(403) // small-ish...
    val timestamp = Timestamp.parse("2025-12-13T12:10:51.482Z-0000-b32f9550ad92ec07")
    assertThat(response.messages)
      .isEqualToList(
        MessageEnvelope(
          timestamp = timestamp,
          isEncrypted = true,
          content =
            Message(
              dataset = "transactions",
              row = "dbad3b3c-df72-4469-a083-4b3e606ad30d",
              column = "tombstone",
              timestamp = timestamp,
              value = MsgNum(1),
            ),
        ),
      )
  }

  private suspend fun readResponse(name: String): SyncResponse {
    val b64 =
      RESOURCES_DIR.resolve(name).source().buffer().use { it.readUtf8().decodeBase64() }
        ?: error("No resource at $name")

    val buffer = Buffer().apply { write(b64) }

    val keys = EncryptionKeys { KEY }
    val contexts = TestCoroutineContexts(EmptyCoroutineContext)
    val decrypter = BufferDecrypterImpl(contexts, keys)
    decoder = SyncResponseDecoderImpl(decrypter)
    return decoder(buffer, metadata)
  }

  private companion object {
    val KEY = "cCclVMAjFoSONwoY8Shs0jUEX8QHZGLOsUymiNQgV8I=".base64()
  }
}
