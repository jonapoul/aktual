package aktual.prefs.components

import aktual.core.icons.AktualIcons
import aktual.core.icons.InformationOutline
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.switch
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

@Composable
fun BooleanPreferenceItem(
  value: Boolean,
  onValueChange: (Boolean) -> Unit,
  title: String,
  subtitle: String?,
  icon: ImageVector?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  includeBackground: Boolean = true,
  bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
  val haptics = LocalHapticFeedback.current
  BasicPreferenceItem(
    modifier = modifier,
    title = title,
    subtitle = subtitle,
    icon = icon,
    enabled = enabled,
    includeBackground = includeBackground,
    onClick = {
      haptics.performHapticFeedback(if (value) ToggleOff else ToggleOn)
      onValueChange(!value)
    },
    bottomContent = bottomContent,
    rightContent = {
      Switch(
        modifier = Modifier.padding(Dimens.Large),
        checked = value,
        onCheckedChange = null,
        enabled = enabled,
        colors = colors.switch(),
      )
    },
  )
}

@Preview
@Composable
private fun PreviewBooleanPreferenceItem(
  @PreviewParameter(BooleanPreferenceItemProvider::class)
  params: ColorParams<BooleanPreferenceItemParams>,
) =
  PreviewWithColorParams(params) {
    BooleanPreferenceItem(
      value = value,
      onValueChange = {},
      title = title,
      subtitle = subtitle,
      icon = icon,
      enabled = enabled,
    )
  }

private value class BooleanPreferenceItemParams(
  val value: Boolean,
  val title: String,
  val subtitle: String?,
  val icon: ImageVector?,
  val enabled: Boolean = true,
)

private class BooleanPreferenceItemProvider :
  ColorParamsProvider<BooleanPreferenceItemParams>(
    "Full" to
      BooleanPreferenceItemParams(
        value = true,
        title = "Change the doodad",
        subtitle =
          "When you change this setting, the doodad will update. This might also affect the thingybob.",
        icon = AktualIcons.InformationOutline,
      ),
    "Plain" to
      BooleanPreferenceItemParams(
        value = false,
        title = "This one has no subtitle and no icon",
        subtitle = null,
        icon = null,
      ),
    "Disabled" to
      BooleanPreferenceItemParams(
        value = true,
        title = "Disabled preference",
        subtitle = "This item is disabled and should appear subdued",
        icon = AktualIcons.InformationOutline,
        enabled = false,
      ),
  )
