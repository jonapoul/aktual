package aktual.core.model

import dev.zacsweers.redacted.annotations.Redacted
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

@Redacted
@JvmInline
@Serializable
value class Password(val value: String) : CharSequence by value {
  companion object {
    val Empty = Password(value = "")
    val Dummy = Password(value = "abcd-1234")
  }
}
