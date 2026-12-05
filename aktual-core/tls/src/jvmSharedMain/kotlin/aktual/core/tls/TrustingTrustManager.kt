package aktual.core.tls

import java.net.Socket
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

/**
 * Asks [platform] first. If it refuses the server's certificate, accepts it anyway when the user
 * trusted that exact certificate for the host and port being connected to. Otherwise records it in
 * [rejected] and fails as before.
 */
@Suppress("CustomX509TrustManager") // Calls the platform trust manager first
class TrustingTrustManager(
  private val platform: X509TrustManager,
  private val trusted: TrustedCertificates,
  private val rejected: RejectedCertificates,
) : X509ExtendedTrustManager() {
  override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) =
    platform.checkServerTrusted(chain, authType)

  override fun checkServerTrusted(
    chain: Array<X509Certificate>,
    authType: String,
    socket: Socket?,
  ) {
    val session = (socket as? SSLSocket)?.handshakeSession
    val hostAndPort = session?.peerHost?.let { HostAndPort(it, session.peerPort) }
    checkServerTrusted(chain, hostAndPort) {
      if (platform is X509ExtendedTrustManager) {
        platform.checkServerTrusted(chain, authType, socket)
      } else {
        platform.checkServerTrusted(chain, authType)
      }
    }
  }

  override fun checkServerTrusted(
    chain: Array<X509Certificate>,
    authType: String,
    engine: SSLEngine?,
  ) {
    val hostAndPort = engine?.peerHost?.let { HostAndPort(it, engine.peerPort) }
    checkServerTrusted(chain, hostAndPort) {
      if (platform is X509ExtendedTrustManager) {
        platform.checkServerTrusted(chain, authType, engine)
      } else {
        platform.checkServerTrusted(chain, authType)
      }
    }
  }

  private inline fun checkServerTrusted(
    chain: Array<X509Certificate>,
    hostAndPort: HostAndPort?,
    checkPlatform: () -> Unit,
  ) {
    try {
      checkPlatform()
    } catch (e: CertificateException) {
      val leaf = chain.firstOrNull()
      if (hostAndPort == null || leaf == null) throw e
      val info = leaf.toCertificateInfo()
      if (trusted[hostAndPort]?.info?.fingerprint == info.fingerprint) return
      rejected.record(hostAndPort, info)
      throw e
    }
  }

  override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
    platform.checkClientTrusted(chain, authType)

  override fun checkClientTrusted(
    chain: Array<X509Certificate>,
    authType: String,
    socket: Socket?,
  ) = platform.checkClientTrusted(chain, authType)

  override fun checkClientTrusted(
    chain: Array<X509Certificate>,
    authType: String,
    engine: SSLEngine?,
  ) = platform.checkClientTrusted(chain, authType)

  override fun getAcceptedIssuers(): Array<X509Certificate> = platform.acceptedIssuers
}
