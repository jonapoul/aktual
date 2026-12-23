package aktual.budget.encryption

import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal actual fun pbkdf2Sha512(
  password: String,
  salt: ByteArray,
  iterations: Int,
  keySize: Int,
): ByteArray {
  val keySpec = PBEKeySpec(password.toCharArray(), salt, iterations, keySize * Byte.SIZE_BITS)
  return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(keySpec).encoded
}
