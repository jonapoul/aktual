package aktual.core.tls

import aktual.core.model.Protocol
import aktual.core.model.ServerUrl

/**
 * The host and port the HTTP client connects to, lowercased like OkHttp does. The port defaults
 * from the protocol when there isn't one. Null when the URL doesn't parse.
 */
val ServerUrl.hostAndPort: HostAndPort?
  get() {
    val authority =
      baseUrl
        .trim()
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('@')
    if (authority.isEmpty() || authority.any { it.isWhitespace() }) return null

    val host: String
    val portText: String
    if (authority.startsWith('[')) {
      val end = authority.indexOf(']')
      if (end < 0) return null
      host = authority.substring(1, end)
      portText = authority.substring(end + 1).removePrefix(":")
    } else {
      host = authority.substringBefore(':')
      portText = authority.substringAfter(':', missingDelimiterValue = "")
    }

    val port = if (portText.isEmpty()) protocol.defaultPort else portText.toIntOrNull()
    if (host.isEmpty() || port == null || port !in PORTS) return null
    return HostAndPort(host.lowercase(), port)
  }

private val PORTS = 1..65535

private val Protocol.defaultPort: Int
  get() =
    when (this) {
      Http -> 80
      Https -> 443
    }
