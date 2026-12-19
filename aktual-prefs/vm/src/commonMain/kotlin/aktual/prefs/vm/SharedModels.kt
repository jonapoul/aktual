package aktual.prefs.vm

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Immutable
data class BooleanPreference(
  val value: Boolean,
  val enabled: Boolean = true,
  val visible: Boolean = true,
  val onChange: (Boolean) -> Unit = {},
)

@Immutable
value class ListPreference<T : Any>(
  val value: T,
  val options: ImmutableList<T>,
  val enabled: Boolean = true,
  val visible: Boolean = true,
  val onChange: (T) -> Unit = {},
)

inline fun <reified E : Enum<E>> ListPreference(
  value: E,
  enabled: Boolean = true,
  visible: Boolean = true,
  noinline onChange: (E) -> Unit = {},
): ListPreference<E> =
  ListPreference(
    value = value,
    options = enumValues<E>().toImmutableList(),
    enabled = enabled,
    visible = visible,
    onChange = onChange,
  )

@Immutable
value class SliderPreference(
  val value: Float,
  val range: ClosedFloatingPointRange<Float>,
  val enabled: Boolean = true,
  val visible: Boolean = true,
  val onChange: (Float) -> Unit = {},
)

fun BlurRadiusPreference(
  value: Float,
  enabled: Boolean = true,
  onChange: (Float) -> Unit = {},
): SliderPreference =
  SliderPreference(value = value, range = 0f..20f, enabled = enabled, onChange = onChange)

fun BlurAlphaPreference(
  value: Float,
  enabled: Boolean = true,
  onChange: (Float) -> Unit = {},
): SliderPreference =
  SliderPreference(value = value, range = 0f..1f, enabled = enabled, onChange = onChange)
