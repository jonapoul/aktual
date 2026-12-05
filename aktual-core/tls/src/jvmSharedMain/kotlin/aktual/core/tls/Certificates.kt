package aktual.core.tls

import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.cert.X509Certificate
import javax.security.auth.x500.X500Principal
import kotlin.time.toKotlinInstant

fun X509Certificate.sha256Fingerprint(): CertificateFingerprint {
  val digest = MessageDigest.getInstance("SHA-256").digest(encoded)
  return CertificateFingerprint(digest.toHexString(HexFormat.UpperCase))
}

fun X509Certificate.toCertificateInfo(): CertificateInfo =
  CertificateInfo(
    fingerprint = sha256Fingerprint(),
    subject = subjectX500Principal.displayName(),
    issuer = issuerX500Principal.displayName(),
    isSelfSigned = isSelfSigned(),
    expiresAt = notAfter.toInstant().toKotlinInstant(),
  )

private fun X509Certificate.isSelfSigned(): Boolean =
  subjectX500Principal == issuerX500Principal &&
    try {
      verify(publicKey)
      true
    } catch (_: GeneralSecurityException) {
      false
    }

// The common name if there is one, otherwise the whole distinguished name
private fun X500Principal.displayName(): String {
  val name = getName(X500Principal.RFC2253)
  val commonName = COMMON_NAME.find(name)?.groupValues?.get(1) ?: return name
  return commonName.replace(ESCAPED, "$1")
}

private val COMMON_NAME = Regex("""(?:^|,)CN=((?:\\.|[^,\\])*)""")
private val ESCAPED = Regex("""\\(.)""")
