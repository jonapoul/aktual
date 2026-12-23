package aktual.budget.encryption

import aktual.budget.resourcePath
import aktual.core.model.KeyId
import aktual.core.model.base64
import aktual.test.TemporaryFolder
import aktual.test.readBytes
import app.cash.burst.InterceptTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.random.Random
import kotlin.test.Test
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.EMPTY
import okio.ByteString.Companion.decodeHex

class EncryptTest {
  @InterceptTest val temporaryFolder = TemporaryFolder()

  @Test
  fun encryptAndDecryptRoundTrip() {
    val encryptedZip = resourcePath("encrypted.zip")
    val encrypted = temporaryFolder / "encrypted.zip"

    // Encrypt the plaintext
    val meta =
      encryptToSink(
        key = KEY,
        keyId = KeyId("test-key"),
        source = temporaryFolder.source(encryptedZip),
        sink = temporaryFolder.sink(encrypted),
        random = Default,
      )

    // Decrypt the encrypted data
    val decrypted = temporaryFolder / "decrypted.zip"
    decryptToSink(
      key = KEY.toByteArray(),
      iv = meta.iv.toByteArray(),
      authTag = meta.authTag.toByteArray(),
      algorithm = meta.algorithm,
      source = temporaryFolder.source(encrypted),
      sink = temporaryFolder.sink(decrypted),
    )

    // Verify the decrypted data matches the original plaintext
    assertThat(temporaryFolder.source(decrypted).readBytes())
      .isEqualTo(temporaryFolder.source(encryptedZip).readBytes())
  }

  @Test
  fun encryptBufferAndDecryptRoundTrip() {
    val plaintext = "Hello, World! This is a test message for encryption."
    val plaintextBuffer = Buffer().writeUtf8(plaintext)

    // Encrypt the buffer
    val encryptedBuffer = Buffer()
    val meta =
      encryptToSink(
        key = KEY,
        keyId = KeyId("test-key"),
        source = plaintextBuffer,
        sink = encryptedBuffer,
        random = Default,
      )

    // Decrypt the encrypted buffer
    val decryptedBuffer = Buffer()
    decryptToSink(
      key = KEY.toByteArray(),
      iv = meta.iv.toByteArray(),
      authTag = meta.authTag.toByteArray(),
      algorithm = meta.algorithm,
      source = encryptedBuffer,
      sink = decryptedBuffer,
    )

    // Verify the decrypted data matches the original plaintext
    assertThat(decryptedBuffer.readUtf8()).isEqualTo(plaintext)
  }

  // Expected bytes come from Python's cryptography package, so they don't depend on our own code
  @Test
  fun `Known ciphertext and tag`() {
    val [ciphertext, meta] = encryptWithFixedIv("Hello, World!")
    assertThat(ciphertext).isEqualTo("02e93fb0a0111fe2a43eb5d351".decodeHex())
    assertThat(meta.iv).isEqualTo("000102030405060708090a0b".decodeHex())
    assertThat(meta.authTag).isEqualTo("adf13acf0145397a0a544bfdd5afa5e1".decodeHex())
    assertThat(meta.algorithm).isEqualTo("aes-256-gcm")
  }

  @Test
  fun `Known tag for empty content`() {
    val [ciphertext, meta] = encryptWithFixedIv("")
    assertThat(ciphertext).isEqualTo(EMPTY)
    assertThat(meta.authTag).isEqualTo("7404a8fb081f00c89b50e68b7302cdb9".decodeHex())
  }

  // Okio's CipherSource crashes on these
  @Test
  fun `Round trip for content shorter than the tag`() {
    listOf("", "a", "0123456789abcdef").forEach { plaintext ->
      val [ciphertext, meta] = encryptWithFixedIv(plaintext)
      val decrypted = Buffer()
      decryptToSink(
        key = KEY.toByteArray(),
        iv = meta.iv.toByteArray(),
        authTag = meta.authTag.toByteArray(),
        algorithm = meta.algorithm,
        source = Buffer().write(ciphertext),
        sink = decrypted,
      )
      assertThat(decrypted.readUtf8()).isEqualTo(plaintext)
    }
  }

  private fun encryptWithFixedIv(plaintext: String): Pair<ByteString, Meta> {
    val encrypted = Buffer()
    val meta =
      encryptToSink(
        key = KEY,
        keyId = KeyId("test-key"),
        source = Buffer().writeUtf8(plaintext),
        sink = encrypted,
        random = CountingRandom,
      )
    return encrypted.readByteString() to meta
  }

  // Generates 0, 1, 2, ...
  private object CountingRandom : Random() {
    override fun nextBits(bitCount: Int): Int = error("Only used for bytes")

    override fun nextBytes(array: ByteArray): ByteArray {
      array.indices.forEach { array[it] = it.toByte() }
      return array
    }
  }

  private companion object {
    val KEY = "i1r2wyw7QrknexacWeQlXtPy/NMbS0CsgXNVD0epFAk=".base64()
  }
}
