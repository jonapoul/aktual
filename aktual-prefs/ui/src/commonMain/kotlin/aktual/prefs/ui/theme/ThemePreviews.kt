package aktual.prefs.ui.theme

import aktual.budget.model.Amount
import aktual.core.icons.AktualIcons
import aktual.core.icons.MoonStars
import aktual.core.icons.Sun
import aktual.core.l10n.Strings
import aktual.core.model.ThemeId
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.formattedString
import aktual.core.ui.tabular
import aktual.prefs.vm.theme.ThemePreview
import aktual.prefs.vm.theme.ThemePreviewMode
import aktual.prefs.vm.theme.ThemeSwatch
import aktual.prefs.vm.theme.swatch
import aktual.theme.Colors
import aktual.theme.DarkColors
import aktual.theme.LightColors
import aktual.theme.MidnightColors
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Alignment.Companion.End
import androidx.compose.ui.Alignment.Companion.Start
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

// Mock screens drawn in the chosen themes' colours
@Composable
internal fun ThemePreviews(
  previews: ImmutableList<ThemePreview>,
  customThemeNames: ImmutableMap<ThemeId, String>,
  modifier: Modifier = Modifier,
) {
  val second = previews.getOrNull(1)

  // Centred, so the first preview slides across as the second one's space grows or shrinks
  Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
    previews.firstOrNull()?.let { PreviewItem(it, customThemeNames) }

    CapturedAnimatedVisibility(
      visible = second != null,
      enter = fadeIn() + expandHorizontally(expandFrom = Start, clip = false),
      exit = fadeOut() + shrinkHorizontally(shrinkTowards = Start, clip = false),
    ) {
      second?.let { preview ->
        PreviewItem(preview, customThemeNames, Modifier.padding(start = PreviewSpacing))
      }
    }
  }
}

@Composable
private fun PreviewItem(
  preview: ThemePreview,
  customThemeNames: ImmutableMap<ThemeId, String>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.width(ThumbnailWidth),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Thumbnail(preview.swatch)
    Label(name = themeName(preview.id, customThemeNames), mode = preview.mode)
  }
}

@Composable
private fun Thumbnail(swatch: ThemeSwatch) {
  val background by animateColorAsState(swatch.background)
  val text by animateColorAsState(swatch.text)
  val surface by animateColorAsState(swatch.surface)
  val surfaceBorder by animateColorAsState(swatch.surfaceBorder)
  val surfaceText by animateColorAsState(swatch.surfaceText)
  val positive by animateColorAsState(swatch.positive)
  val negative by animateColorAsState(swatch.negative)
  val accent by animateColorAsState(swatch.accent)
  val accentText by animateColorAsState(swatch.accentText)

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = ThumbnailHeight)
        .clip(ThumbnailShape)
        .border(1.dp, colors.textTertiary, ThumbnailShape)
        .background(background)
        .padding(8.dp)
        .clearAndSetSemantics {},
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = Strings.settingsThemePreviewHeader,
        style = typography.labelMedium,
        fontWeight = Medium,
        color = text,
        maxLines = 1,
        overflow = Ellipsis,
      )
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(surface, CardShape)
            .border(1.dp, surfaceBorder, CardShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        TransactionRow(
          payee = Strings.settingsSamplePayeeGroceries,
          amount = SampleSpend,
          payeeColor = surfaceText,
          amountColor = negative,
        )
        TransactionRow(
          payee = Strings.settingsSamplePayeeSalary,
          amount = SampleIncome,
          payeeColor = surfaceText,
          amountColor = positive,
        )
      }
    }
    Text(
      modifier =
        Modifier.padding(top = 6.dp)
          .background(accent, ButtonShape)
          .padding(horizontal = 10.dp, vertical = 2.dp)
          .align(End),
      text = Strings.commonSave,
      style = typography.labelSmall,
      fontSize = textSizes.tiny,
      color = accentText,
      maxLines = 1,
    )
  }
}

@Composable
private fun TransactionRow(payee: String, amount: Amount, payeeColor: Color, amountColor: Color) {
  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      modifier = Modifier.weight(1f),
      text = payee,
      style = typography.labelSmall,
      fontSize = textSizes.tiny,
      color = payeeColor,
      maxLines = 1,
      overflow = Ellipsis,
    )
    Text(
      text = amount.formattedString(includeSign = true, isPrivacyEnabled = false),
      style = typography.labelSmall.tabular(),
      fontSize = textSizes.tiny,
      color = amountColor,
      maxLines = 1,
    )
  }
}

@Composable
private fun Label(name: String, mode: ThemePreviewMode) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(4.dp, CenterHorizontally),
    verticalAlignment = CenterVertically,
  ) {
    val icon =
      when (mode) {
        Always -> null
        Day -> AktualIcons.Sun
        Night -> AktualIcons.MoonStars
      }
    if (icon != null) {
      Icon(
        modifier = Modifier.size(14.dp),
        imageVector = icon,
        contentDescription = null,
        tint = colors.text,
      )
    }
    Text(
      text = name,
      style = typography.bodyMedium,
      color = colors.text,
      maxLines = 1,
      overflow = Ellipsis,
    )
  }
}

private val SampleSpend = Amount(-12.50)
private val SampleIncome = Amount(100.00)

private val ThumbnailWidth = 148.dp
private val PreviewSpacing = 12.dp
private val ThumbnailHeight = 92.dp
private val ThumbnailShape = RoundedCornerShape(6.dp)
private val CardShape = RoundedCornerShape(4.dp)
private val ButtonShape = RoundedCornerShape(3.dp)

@Preview
@Composable
private fun PreviewThemePreviewsSingle(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ThemePreviews(
      previews =
        persistentListOf(
          ThemePreview(MidnightColors.id, Always, MidnightColors.swatch()),
        ),
      customThemeNames = persistentMapOf(),
    )
  }

@Preview
@Composable
private fun PreviewThemePreviewsSplit(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ThemePreviews(
      previews =
        persistentListOf(
          ThemePreview(LightColors.id, Day, LightColors.swatch()),
          ThemePreview(DarkColors.id, Night, DarkColors.swatch()),
        ),
      customThemeNames = persistentMapOf(),
    )
  }
