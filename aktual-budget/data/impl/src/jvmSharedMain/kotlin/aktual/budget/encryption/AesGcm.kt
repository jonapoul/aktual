package aktual.budget.encryption

import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray =
  cipher(Cipher.ENCRYPT_MODE, key, iv).doFinal(plaintext)

internal actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray =
  cipher(Cipher.DECRYPT_MODE, key, iv).doFinal(ciphertext)

private fun cipher(mode: Int, key: ByteArray, iv: ByteArray): Cipher {
  val gcmSpec = GCMParameterSpec(AUTH_TAG_SIZE * Byte.SIZE_BITS, iv)
  return Cipher.getInstance("AES/GCM/NoPadding").apply {
    init(mode, SecretKeySpec(key, "AES"), gcmSpec)
  }
}
