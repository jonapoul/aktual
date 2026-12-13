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
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.ShimmerLine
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Alignment.Companion.End
import androidx.compose.ui.Alignment.Companion.Start
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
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

  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    // Always leaves room for two, so the first doesn't resize as the second comes and goes
    val itemWidth = min(ThumbnailWidth, (maxWidth - PreviewSpacing) / 2)

    // Centred, so the first preview slides across as the second one's space grows or shrinks
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
      PreviewItem(previews.first(), customThemeNames, Modifier.width(itemWidth))

      CapturedAnimatedVisibility(
        visible = second != null,
        enter = fadeIn() + expandHorizontally(expandFrom = Start, clip = false),
        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Start, clip = false),
      ) {
        second?.let { preview ->
          PreviewItem(
            preview = preview,
            customThemeNames = customThemeNames,
            modifier = Modifier.padding(start = PreviewSpacing).width(itemWidth),
          )
        }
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
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(Dimens.Large),
  ) {
    val swatch = preview.swatch
    if (swatch == null) {
      LoadingPreview()
    } else {
      Thumbnail(swatch)
      Label(name = themeName(preview.id, customThemeNames), mode = preview.mode)
    }
  }
}

// Keep in sync with Thumbnail and Label
@Composable
private fun ColumnScope.LoadingPreview() {
  val shimmer = rememberShimmer(Window)

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = ThumbnailHeight)
        .border(1.dp, colors.textTertiary, ThumbnailShape)
        .padding(ThumbnailPadding)
        .shimmer(shimmer),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(HeaderSpacing)) {
      ShimmerLine(typography.labelMedium, Modifier.fillMaxWidth(fraction = 0.5f))
      Column(modifier = Modifier.fillMaxWidth().padding(CardPadding)) {
        repeat(times = 2) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            ShimmerLine(sampleTextStyle(), Modifier.width(48.dp))
            ShimmerLine(sampleTextStyle(), Modifier.width(36.dp))
          }
        }
      }
    }
    Text(
      modifier =
        Modifier.padding(top = ButtonSpacing)
          .width(44.dp)
          .background(colors.text, MiniButtonShape)
          .padding(ButtonPadding)
          .align(End),
      text = "",
      style = sampleTextStyle(),
      maxLines = 1,
    )
  }

  ShimmerLine(
    style = typography.bodyMedium,
    modifier = Modifier.fillMaxWidth(fraction = 0.5f).align(CenterHorizontally).shimmer(shimmer),
  )
}

@Composable
@ReadOnlyComposable
private fun sampleTextStyle(): TextStyle = typography.labelSmall.copy(fontSize = textSizes.tiny)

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
        .padding(ThumbnailPadding)
        .clearAndSetSemantics {},
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(HeaderSpacing)) {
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
            .background(surface, MiniCardShape)
            .border(1.dp, surfaceBorder, MiniCardShape)
            .padding(CardPadding),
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
        Modifier.padding(top = ButtonSpacing)
          .background(accent, MiniButtonShape)
          .padding(ButtonPadding)
          .align(End),
      text = Strings.commonSave,
      style = sampleTextStyle(),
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
      style = sampleTextStyle(),
      color = payeeColor,
      maxLines = 1,
      overflow = Ellipsis,
    )
    Text(
      text = amount.formattedString(includeSign = true, isPrivacyEnabled = false),
      style = sampleTextStyle().tabular(),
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
private val ThumbnailPadding = 8.dp
private val HeaderSpacing = 4.dp
private val CardPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
private val ButtonSpacing = 6.dp
private val ButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
private val ThumbnailShape = RoundedCornerShape(6.dp)
// Scaled down to fit the thumbnail
private val MiniCardShape = RoundedCornerShape(4.dp)
private val MiniButtonShape = RoundedCornerShape(3.dp)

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

// The light theme is built in, so only the dark one has to load
@Preview
@Composable
private fun PreviewThemePreviewsLoading(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ThemePreviews(
      previews =
        persistentListOf(
          ThemePreview(LightColors.id, Day, LightColors.swatch()),
          ThemePreview(ThemeId("user/theme"), Night, swatch = null),
        ),
      customThemeNames = persistentMapOf(),
    )
  }
