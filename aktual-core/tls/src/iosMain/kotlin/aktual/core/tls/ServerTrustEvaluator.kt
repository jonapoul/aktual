package aktual.core.tls

import aktual.log
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readBytes
import okio.ByteString
import okio.ByteString.Companion.toByteString
import platform.CoreFoundation.CFArrayGetCount
import platform.CoreFoundation.CFArrayGetValueAtIndex
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFRelease
import platform.Security.SecCertificateCopyData
import platform.Security.SecCertificateRef
import platform.Security.SecTrustCopyCertificateChain
import platform.Security.SecTrustEvaluateWithError
import platform.Security.SecTrustRef

/**
 * Asks iOS first, which also checks the certificate's names match the host. If it refuses, accepts
 * the certificate anyway when the user trusted that exact one for the host and port. Otherwise
 * records it in [rejected].
 */
@OptIn(ExperimentalForeignApi::class)
class ServerTrustEvaluator(
  private val trusted: TrustedCertificates,
  private val rejected: RejectedCertificates,
) {
  fun evaluate(trust: SecTrustRef, host: String, port: Int): ServerTrustResult {
    if (SecTrustEvaluateWithError(trust, null)) return PlatformTrusted
    val der = trust.leafCertificate() ?: return Rejected
    val info =
      try {
        parseCertificate(der)
      } catch (e: IllegalArgumentException) {
        log.w(e) { "Failed reading certificate for $host:$port" }
        return Rejected
      }
    val hostAndPort = HostAndPort(host.removeSurrounding("[", "]").lowercase(), port)
    if (trusted[hostAndPort]?.info?.fingerprint == info.fingerprint) return UserTrusted
    rejected.record(hostAndPort, info)
    return Rejected
  }

  private fun SecTrustRef.leafCertificate(): ByteString? {
    val chain = SecTrustCopyCertificateChain(this) ?: return null
    try {
      if (CFArrayGetCount(chain) == 0L) return null
      @Suppress("UNCHECKED_CAST")
      val leaf = CFArrayGetValueAtIndex(chain, 0) as SecCertificateRef? ?: return null
      val data = SecCertificateCopyData(leaf) ?: return null
      try {
        return CFDataGetBytePtr(data)?.readBytes(CFDataGetLength(data).toInt())?.toByteString()
      } finally {
        CFRelease(data)
      }
    } finally {
      CFRelease(chain)
    }
  }
}

enum class ServerTrustResult {
  PlatformTrusted,
  UserTrusted,
  Rejected,
}
