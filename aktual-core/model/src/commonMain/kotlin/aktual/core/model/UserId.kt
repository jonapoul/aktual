package aktual.core.model

import kotlinx.serialization.Serializable

@JvmInline
@Serializable
value class UserId(val value: String) {
  override fun toString(): String = value
}
