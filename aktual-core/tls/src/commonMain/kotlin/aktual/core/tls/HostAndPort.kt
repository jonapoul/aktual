package aktual.core.tls

data class HostAndPort(val host: String, val port: Int) {
  override fun toString(): String = "$host:$port"
}
