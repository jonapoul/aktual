package aktual.core.tls

value class HostAndPort(val host: String, val port: Int) {
  override fun toString(): String = "$host:$port"
}
