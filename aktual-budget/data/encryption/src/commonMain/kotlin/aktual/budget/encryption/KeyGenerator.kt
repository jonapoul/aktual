package aktual.budget.encryption

import aktual.core.model.Key
import aktual.core.model.KeyDerivationAlgorithm
import aktual.core.model.KeyDerivationAlgorithm.Companion.Pbkdf2Sha512
import aktual.core.model.Password
import okio.ByteString
import okio.ByteString.Companion.toByteString

// Ref packages/loot-core/src/server/encryption/index.ts => createFromPassword()
fun generateKeyFromPassword(password: Password, salt: ByteString, iterations: Int): Key {
  val key =
    pbkdf2Sha512(
      password = password.value,
      salt = salt.base64().encodeToByteArray(),
      iterations = iterations,
      keySize = KEY_SIZE,
    )
  return Key(encoded = key.toByteString())
}

/**
 * Returns the PBKDF2 iteration count for a key's stored derivation settings, or null if we can't
 * derive the key with them. Keys with no stored settings use [LEGACY_ITERATIONS].
 *
 * Ref packages/loot-core/src/server/encryption/kdf.ts => parseKeyDerivation()
 */
fun keyDerivationIterations(algorithm: KeyDerivationAlgorithm?, iterations: Long?): Int? =
  when {
    algorithm == null && iterations == null -> LEGACY_ITERATIONS
    algorithm != Pbkdf2Sha512 || iterations == null -> null
    iterations !in LEGACY_ITERATIONS..MAX_ITERATIONS -> null
    else -> iterations.toInt()
  }

const val LEGACY_ITERATIONS = 10_000

// Bounds what the server can ask for, so a bad value can't hang the app
private const val MAX_ITERATIONS = 10_000_000

private const val KEY_SIZE = 32 // bytes
