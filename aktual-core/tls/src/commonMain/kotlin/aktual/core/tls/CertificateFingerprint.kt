package aktual.core.tls

import kotlin.jvm.JvmInline

/** SHA-256 of a certificate, as 64 uppercase hex characters with no separators. */
@JvmInline
value class CertificateFingerprint(val hex: String) {
  init {
    require(hex.length == LENGTH && hex.all { it in HEX_DIGITS }) { "Invalid fingerprint: $hex" }
  }

  val bytes: List<String>
    get() = hex.chunked(2)

  override fun toString(): String = bytes.joinToString(separator = ":")

  private companion object {
    const val LENGTH = 64
    const val HEX_DIGITS = "0123456789ABCDEF"
  }
}
