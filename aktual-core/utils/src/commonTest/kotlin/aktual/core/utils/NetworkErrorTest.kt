package aktual.core.utils

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.io.IOException as KtorIOException
import kotlinx.serialization.SerializationException
import okio.IOException as OkioIOException

class NetworkErrorTest {
  @Test
  fun `IO exceptions from any library are network errors`() {
    assertThat(KtorIOException("offline").isNetworkError()).isTrue()
    assertThat(OkioIOException("offline").isNetworkError()).isTrue()
    val blocked = LocalNetworkBlockedException("blocked", cause = OkioIOException("timeout"))
    assertThat(blocked.isNetworkError()).isTrue()
  }

  @Test
  fun `Other exceptions are not network errors`() {
    assertThat(SerializationException("bad JSON").isNetworkError()).isFalse()
    assertThat(IllegalStateException(OkioIOException("offline")).isNetworkError()).isFalse()
  }
}
