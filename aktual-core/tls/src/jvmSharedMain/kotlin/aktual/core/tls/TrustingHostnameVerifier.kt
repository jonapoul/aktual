package aktual.core.tls

import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSession

/**
 * Accepts a certificate the user trusted for this host and port even when its names don't match the
 * host, like a self-signed certificate reached by IP address. Everything else goes to [fallback].
 */
class TrustingHostnameVerifier(
  private val trusted: TrustedCertificates,
  private val fallback: HostnameVerifier,
) : HostnameVerifier {
  override fun verify(hostname: String, session: SSLSession): Boolean =
    fallback.verify(hostname, session) || isTrusted(hostname, session)

  private fun isTrusted(hostname: String, session: SSLSession): Boolean {
    val leaf =
      try {
        session.peerCertificates.firstOrNull() as? X509Certificate
      } catch (_: SSLPeerUnverifiedException) {
        null
      } ?: return false
    val trustedCert = trusted[HostAndPort(hostname, session.peerPort)] ?: return false
    return trustedCert.info.fingerprint == leaf.sha256Fingerprint()
  }
}
