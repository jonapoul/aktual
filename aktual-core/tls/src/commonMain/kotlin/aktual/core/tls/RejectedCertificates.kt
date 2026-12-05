package aktual.core.tls

/** The last certificate refused for each host and port, so the UI can offer to trust it. */
interface RejectedCertificates {
  operator fun get(hostAndPort: HostAndPort): CertificateInfo?

  fun record(hostAndPort: HostAndPort, info: CertificateInfo)

  fun clear(hostAndPort: HostAndPort)
}
