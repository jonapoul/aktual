package aktual.core.tls

import aktual.core.model.ServerUrl
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class ServerUrlHostAndPortTest {
  @Test
  fun `Uses the port in the URL`() {
    assertThat(ServerUrl(Https, "budget.home.lan:5006/actual").hostAndPort)
      .isEqualTo(HostAndPort("budget.home.lan", 5006))
    assertThat(ServerUrl(Http, "[fd00::5]:5006").hostAndPort)
      .isEqualTo(HostAndPort("fd00::5", 5006))
  }

  @Test
  fun `Defaults the port from the protocol`() {
    assertThat(ServerUrl(Https, "budget.example.com").hostAndPort)
      .isEqualTo(HostAndPort("budget.example.com", 443))
    assertThat(ServerUrl(Http, "192.168.1.20").hostAndPort)
      .isEqualTo(HostAndPort("192.168.1.20", 80))
  }

  @Test
  fun `Strips user info, path, query and fragment, and lowercases the host`() {
    assertThat(ServerUrl(Https, "user@Budget.Home.lan:5006/a?b=1#c").hostAndPort)
      .isEqualTo(HostAndPort("budget.home.lan", 5006))
    assertThat(ServerUrl(Https, "nas?x=1").hostAndPort).isEqualTo(HostAndPort("nas", 443))
  }

  @Test
  fun `Null for unparseable URLs`() {
    assertThat(ServerUrl(Http, "bad host").hostAndPort).isNull()
    assertThat(ServerUrl(Http, "host:port").hostAndPort).isNull()
    assertThat(ServerUrl(Http, "host:70000").hostAndPort).isNull()
    assertThat(ServerUrl(Http, "[fd00::5").hostAndPort).isNull()
  }
}
