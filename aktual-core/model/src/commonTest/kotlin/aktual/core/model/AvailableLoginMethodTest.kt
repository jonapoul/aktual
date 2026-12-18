package aktual.core.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class AvailableLoginMethodTest {
  @Test
  fun `Decode from JSON`() {
    val method = AktualJson.decodeFromString<AvailableLoginMethod>(JSON)
    assertThat(method).isEqualTo(METHOD)
  }

  @Test
  fun `Encode to JSON`() {
    val json = AktualJson.encodeToString(METHOD)
    assertThat(json).isEqualTo(JSON)
  }

  private companion object {
    const val JSON = """{"method":"openid","displayName":"OpenID","active":1}"""
    val METHOD = AvailableLoginMethod(method = OpenId, displayName = "OpenID", isActive = true)
  }
}
