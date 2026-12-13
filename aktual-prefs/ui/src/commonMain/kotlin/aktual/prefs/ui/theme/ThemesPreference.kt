package aktual.prefs.ui.theme

import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.l10n.Strings
import aktual.core.model.ThemeId
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Chip
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RadioOptionRow
import aktual.core.ui.RowShape
import aktual.core.ui.disabled
import aktual.core.ui.disabledIf
import aktual.core.ui.radioButton
import aktual.prefs.components.PreferenceGroup
import aktual.prefs.vm.theme.LocalTheme
import aktual.prefs.vm.theme.ThemeSwatch
import aktual.prefs.vm.theme.swatch
import aktual.theme.Colors
import aktual.theme.DarkColors
import aktual.theme.LightColors
import aktual.theme.MidnightColors
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun ThemesPreference(
  localThemes: ImmutableList<LocalTheme>,
  selectedTheme: ThemeId?,
  enabled: Boolean,
  onAction: OnAction<ThemeSettingsAction>,
  modifier: Modifier = Modifier,
) {
  PreferenceGroup(
    modifier = modifier,
    title = Strings.settingsThemeList,
    subtitle = Strings.settingsThemeListDesc,
  ) {
    BuiltInThemes.fastForEach { theme ->
      ThemeItem(
        id = theme.id,
        name = theme.name(),
        swatch = theme.swatch,
        isLocal = false,
        selectedId = selectedTheme,
        enabled = enabled,
        onAction = onAction,
      )
    }

    if (localThemes.isNotEmpty()) {
      ThemeDivider()
      localThemes.fastForEach { theme ->
        ThemeItem(
          id = theme.id,
          name = theme.name,
          swatch = theme.swatch,
          isLocal = true,
          selectedId = selectedTheme,
          enabled = enabled,
          onAction = onAction,
        )
      }
    }
  }
}

private data class BuiltInTheme(val id: ThemeId, val swatch: ThemeSwatch)

@Composable
private fun BuiltInTheme.name(): String =
  when (id) {
    LightColors.id -> Strings.commonLight
    DarkColors.id -> Strings.commonDark
    MidnightColors.id -> Strings.settingsThemeMidnight
    else -> error("No other built-in themes: $id")
  }

private val BuiltInThemes: List<BuiltInTheme> by lazy {
  listOf(LightColors, DarkColors, MidnightColors).map { BuiltInTheme(it.id, it.swatch()) }
}

// Between groups of rows in a theme list
@Composable
internal fun ThemeDivider() =
  HorizontalDivider(
    modifier = Modifier.padding(horizontal = Dimens.Large, vertical = Dimens.Medium),
    color = colors.settingsCardBorder,
  )

@Composable
private fun ThemeItem(
  id: ThemeId,
  name: String,
  swatch: ThemeSwatch,
  isLocal: Boolean,
  selectedId: ThemeId?,
  enabled: Boolean,
  onAction: OnAction<ThemeSettingsAction>,
) {
  RadioOptionRow(
    isSelected = selectedId == id,
    enabled = enabled,
    onClick = { onAction(SelectTheme(id)) },
  ) {
    Row(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
      verticalAlignment = CenterVertically,
    ) {
      Text(
        modifier = Modifier.weight(1f, fill = false),
        text = name,
        maxLines = 1,
        overflow = Ellipsis,
      )

      if (isLocal) {
        Chip(text = Strings.settingsThemeLocalBadge, size = Small)
      }
    }

    val palette =
      remember(swatch) { persistentListOf(swatch.background, swatch.surface, swatch.accent) }
    PaletteDots(palette = palette, enabled = enabled)

    AktualIconButton(
      imageVector = AktualIcons.CheveronRight,
      contentDescription = Strings.settingsThemePreview(name),
      onClick = { onAction(InspectTheme(id)) },
    )
  }
}

@Preview
@Composable
private fun PreviewThemesPreference(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ThemesPreference(
      localThemes =
        persistentListOf(
          LocalTheme(ThemeId("@local/a"), "Light (copy)", LightColors.swatch()),
          LocalTheme(ThemeId("@local/b"), "Midnight with stripes", MidnightColors.swatch()),
        ),
      selectedTheme = ThemeId("@local/b"),
      enabled = true,
      onAction = {},
    )
  }

@Preview
@Composable
private fun PreviewThemesPreferenceDisabled(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    ThemesPreference(
      localThemes = persistentListOf(),
      selectedTheme = LightColors.id,
      enabled = false,
      onAction = {},
    )
  }
