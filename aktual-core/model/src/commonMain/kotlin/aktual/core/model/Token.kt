package aktual.core.model

import dev.zacsweers.redacted.annotations.Redacted
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

@Redacted
@Serializable
@JvmInline
value class Token(val value: String) {
  // Budget API keys, as opposed to a session from logging in with a password or OpenID
  val isApiKey: Boolean
    get() = value.startsWith(API_KEY_PREFIX)

  companion object {
    private const val API_KEY_PREFIX = "actual_"
  }
}
