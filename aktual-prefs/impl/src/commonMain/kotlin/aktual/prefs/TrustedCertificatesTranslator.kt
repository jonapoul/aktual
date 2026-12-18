package aktual.prefs

import aktual.core.tls.CertificateFingerprint
import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.TrustedCertificate
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal object TrustedCertificatesTranslator : Translator<String, List<TrustedCertificate>> {
  private val json = Json { ignoreUnknownKeys = true }

  override fun encode(value: List<TrustedCertificate>): String =
    json.encodeToString(value.map { it.toStored() })

  override fun decode(value: String): List<TrustedCertificate>? =
    try {
      json.decodeFromString<List<StoredCertificate>>(value).map { it.toModel() }
    } catch (_: SerializationException) {
      null
    } catch (_: IllegalArgumentException) {
      null
    }

  @Serializable
  private value class StoredCertificate(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val subject: String,
    val issuer: String,
    val isSelfSigned: Boolean,
    val expiresAt: Long,
    val trustedAt: Long,
  )

  private fun TrustedCertificate.toStored() =
    StoredCertificate(
      host = hostAndPort.host,
      port = hostAndPort.port,
      fingerprint = info.fingerprint.hex,
      subject = info.subject,
      issuer = info.issuer,
      isSelfSigned = info.isSelfSigned,
      expiresAt = info.expiresAt.toEpochMilliseconds(),
      trustedAt = trustedAt.toEpochMilliseconds(),
    )

  private fun StoredCertificate.toModel() =
    TrustedCertificate(
      hostAndPort = HostAndPort(host, port),
      info =
        CertificateInfo(
          fingerprint = CertificateFingerprint(fingerprint),
          subject = subject,
          issuer = issuer,
          isSelfSigned = isSelfSigned,
          expiresAt = Instant.fromEpochMilliseconds(expiresAt),
        ),
      trustedAt = Instant.fromEpochMilliseconds(trustedAt),
    )
}
