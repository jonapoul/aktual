package aktual.core.model

import dev.zacsweers.redacted.annotations.Redacted
import javax.crypto.SecretKey
import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import okio.ByteString

@JvmInline
@Serializable
value class KeyId(val value: String) : Comparable<KeyId> {
  constructor(uuid: Uuid) : this(uuid.toString())

  override fun toString(): String = value

  override fun compareTo(other: KeyId) = value.compareTo(other.value)
}

@JvmInline
@Serializable
value class KeyDerivationAlgorithm(val value: String) {
  override fun toString(): String = value

  companion object {
    val Pbkdf2Sha512 = KeyDerivationAlgorithm("pbkdf2-sha512")
  }
}

@Redacted value class Key(val raw: SecretKey, val encoded: ByteString)
