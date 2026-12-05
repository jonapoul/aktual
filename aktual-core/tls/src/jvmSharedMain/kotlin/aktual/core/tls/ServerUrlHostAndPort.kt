package aktual.core.tls

import aktual.core.model.Protocol
import aktual.core.model.ServerUrl
import aktual.core.utils.host
import java.net.URI
import java.net.URISyntaxException

/** Null when the URL doesn't parse. The port defaults from the protocol when there isn't one. */
val ServerUrl.hostAndPort: HostAndPort?
  get() {
    val host = host ?: return null
    val port =
      try {
        URI("http://${baseUrl.trim()}").port
      } catch (_: URISyntaxException) {
        return null
      }
    return HostAndPort(host, if (port == -1) protocol.defaultPort else port)
  }

private val Protocol.defaultPort: Int
  get() =
    when (this) {
      Http -> 80
      Https -> 443
    }
