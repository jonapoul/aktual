package aktual.prefs.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.InformationOutline
import aktual.core.model.toFixed
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.disabledIf
import aktual.core.ui.slider
import aktual.core.ui.tabular
import aktual.prefs.components.BasicPreferenceItem
import aktual.prefs.vm.SliderPreference
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

@Composable
internal fun SliderPreferenceItem(
  preference: SliderPreference,
  title: String,
  subtitle: String?,
  icon: ImageVector?,
  modifier: Modifier = Modifier,
  includeBackground: Boolean = true,
  onValueChanging: (Float) -> Unit = {},
) {
  if (!preference.visible) return
  SliderPreferenceItem(
    value = preference.value,
    range = preference.range,
    onValueChange = preference.onChange,
    enabled = preference.enabled,
    title = title,
    subtitle = subtitle,
    icon = icon,
    modifier = modifier,
    includeBackground = includeBackground,
    onValueChanging = onValueChanging,
  )
}

@Composable
internal fun SliderPreferenceItem(
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  title: String,
  subtitle: String?,
  icon: ImageVector?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  includeBackground: Boolean = true,
  onValueChanging: (Float) -> Unit = {},
) {
  val sliderState = remember(value, range) { SliderState(value = value, trackRange = range) }
  BasicPreferenceItem(
    modifier = modifier,
    title = title,
    subtitle = subtitle,
    icon = icon,
    enabled = enabled,
    includeBackground = includeBackground,
    onClick = null,
    bottomContent = {
      Row(verticalAlignment = CenterVertically) {
        Slider(
          modifier = Modifier.weight(1f),
          state = sliderState,
          onValueChange = { newValue ->
            sliderState.value = newValue
            onValueChanging(newValue)
          },
          onValueChangeFinished = { onValueChange(sliderState.value) },
          enabled = enabled,
          colors = colors.slider(),
        )

        val measurer = rememberTextMeasurer()
        val style = LocalTextStyle.current.tabular()
        val result = remember(measurer, style) { measurer.measure(MEASURE_VALUE.toFixed(1), style) }
        val width = with(LocalDensity.current) { result.size.width.toDp() }
        Text(
          modifier = Modifier.padding(horizontal = Dimens.Large).width(width),
          text = sliderState.value.toFixed(1),
          textAlign = End,
          maxLines = 1,
          overflow = Ellipsis,
          style = style,
          color = colors.text.disabledIf(!enabled),
        )
      }
    },
  )
}

private const val MEASURE_VALUE = 100f

@Preview
@Composable
private fun PreviewSliderPreferenceItem(
  @PreviewParameter(SliderPreferenceItemProvider::class)
  params: ColorParams<SliderPreferenceItemParams>,
) =
  PreviewWithColorParams(params) {
    SliderPreferenceItem(
      value = value,
      range = range,
      onValueChange = {},
      title = title,
      subtitle = subtitle,
      icon = icon,
      enabled = enabled,
    )
  }

private data class SliderPreferenceItemParams(
  val value: Float,
  val range: ClosedFloatingPointRange<Float>,
  val title: String,
  val subtitle: String?,
  val icon: ImageVector?,
  val enabled: Boolean = true,
)

private class SliderPreferenceItemProvider :
  ColorParamsProvider<SliderPreferenceItemParams>(
    "Full" to
      SliderPreferenceItemParams(
        value = 0f,
        range = 0f..100f,
        title = "Change the doodad",
        subtitle =
          "When you change this setting, the doodad will update. This might also affect the thingybob.",
        icon = AktualIcons.InformationOutline,
      ),
    "Plain" to
      SliderPreferenceItemParams(
        value = 50f,
        range = 0f..100f,
        title = "This one has no subtitle and no icon",
        subtitle = null,
        icon = null,
      ),
    "Disabled" to
      SliderPreferenceItemParams(
        value = 100f,
        range = 0f..100f,
        title = "Disabled preference",
        subtitle = "This item is disabled and should appear subdued",
        icon = AktualIcons.InformationOutline,
        enabled = false,
      ),
  )

// Holds a slider's value while it's dragged, since the preference only saves on release. Resets
// when the saved value changes
@Composable
internal fun rememberSliderDraft(preference: SliderPreference): MutableFloatState =
  remember(preference.value) { mutableFloatStateOf(preference.value) }
