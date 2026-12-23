package aktual.budget.encryption

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCKeyDerivationPBKDF
import platform.CoreCrypto.kCCPBKDF2
import platform.CoreCrypto.kCCPRFHmacAlgSHA512
import platform.CoreCrypto.kCCSuccess

@OptIn(ExperimentalForeignApi::class)
internal actual fun pbkdf2Sha512(
  password: String,
  salt: ByteArray,
  iterations: Int,
  keySize: Int,
): ByteArray {
  val key = UByteArray(keySize)
  val status =
    salt.asUByteArray().usePinned { pinnedSalt ->
      key.usePinned { pinnedKey ->
        CCKeyDerivationPBKDF(
          algorithm = kCCPBKDF2,
          password = password,
          passwordLen = password.encodeToByteArray().size.convert(),
          salt = pinnedSalt.addressOf(0),
          saltLen = salt.size.convert(),
          prf = kCCPRFHmacAlgSHA512,
          rounds = iterations.convert(),
          derivedKey = pinnedKey.addressOf(0),
          derivedKeyLen = keySize.convert(),
        )
      }
    }
  check(status == kCCSuccess) { "Failed deriving key: $status" }
  return key.asByteArray()
}
