package aktual.prefs.ui.root

import aktual.core.icons.AktualIcons
import aktual.core.icons.Calendar3
import aktual.core.icons.CheveronRight
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.disabledIf
import aktual.prefs.components.BasicPreferenceItem
import aktual.theme.Colors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun SubSettingsItem(
  title: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  isEnabled: Boolean = true,
) {
  BasicPreferenceItem(
    modifier = modifier,
    title = title,
    subtitle = subtitle,
    icon = icon,
    onClick = onClick,
    enabled = isEnabled,
    rightContent = {
      Icon(
        modifier = Modifier.padding(end = Dimens.Large).size(ChevronSize),
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
        tint = colors.settingsCardTextSubdued.disabledIf(!isEnabled),
      )
    },
  )
}

private val ChevronSize = 20.dp

@Preview
@Composable
private fun PreviewSubSettingsItem(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Medium)) {
      listOf(true, false).forEach { isEnabled ->
        SubSettingsItem(
          title = "Schedules",
          icon = AktualIcons.Calendar3,
          isEnabled = isEnabled,
          onClick = {},
        )
      }
    }
  }
