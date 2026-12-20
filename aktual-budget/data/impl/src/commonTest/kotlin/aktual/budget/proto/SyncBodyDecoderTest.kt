package aktual.budget.proto

import aktual.budget.encryption.BufferDecrypterImpl
import aktual.core.model.base64
import aktual.core.utils.EncryptionKeys
import aktual.test.RESOURCES_DIR
import aktual.test.TestCoroutineContexts
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEmpty
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import okio.ByteString
import okio.ByteString.Companion.decodeBase64
import okio.buffer
import okio.source

class SyncBodyDecoderTest {
  private val contexts = TestCoroutineContexts(EmptyCoroutineContext)

  @Test
  fun `Decodes an unencrypted request`() = runTest {
    val body = decoder(key = null).request(read("proto-request-unencrypted-added.txt"))
    assertThat(body.keyId).isNull()
    assertThat(body.messages.first()).isInstanceOf<SyncBodyMessage.Plain>()
  }

  @Test
  fun `Decodes an empty request`() = runTest {
    val body = decoder(key = null).request(read("proto-request-unencrypted-empty.txt"))
    assertThat(body.messages).isEmpty()
  }

  @Test
  fun `Decrypts response messages when the key is known`() = runTest {
    val body = decoder(KEY).response(read("proto-response-deleted-small.txt"), keyId = null)
    assertThat(body.merkle.length).isEqualTo(403)
    assertThat(body.messages)
      .isEqualTo(
        listOf(
          SyncBodyMessage.Plain(
            timestamp = "2025-12-13T12:10:51.482Z-0000-b32f9550ad92ec07",
            dataset = "transactions",
            row = "dbad3b3c-df72-4469-a083-4b3e606ad30d",
            column = "tombstone",
            value = "N:1",
          ),
        ),
      )
  }

  @Test
  fun `Leaves messages encrypted when the key is missing`() = runTest {
    val body = decoder(key = null).response(read("proto-response-deleted-small.txt"), null)
    assertThat(body.messages).hasSize(1)
    assertThat(body.messages.single()).isInstanceOf<SyncBodyMessage.Encrypted>()
  }

  @Test
  fun `Leaves request messages encrypted when the key is missing`() = runTest {
    val body = decoder(key = null).request(read("proto-request-encrypted-new-account.txt"))
    assertThat(body.messages).isNotEmpty()
    assertThat(body.messages.all { it is Encrypted }).isTrue()
  }

  private fun decoder(key: ByteString?) =
    SyncBodyDecoderImpl(BufferDecrypterImpl(contexts, EncryptionKeys { key }))

  private fun read(name: String): ByteString =
    RESOURCES_DIR.resolve(name).source().buffer().use { it.readUtf8().decodeBase64() }
      ?: error("No resource at $name")

  private companion object {
    val KEY = "cCclVMAjFoSONwoY8Shs0jUEX8QHZGLOsUymiNQgV8I=".base64()
  }
}
