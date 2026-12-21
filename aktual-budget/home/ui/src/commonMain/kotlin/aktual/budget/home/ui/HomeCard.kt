package aktual.budget.home.ui

import aktual.budget.model.Amount
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.CheveronRight
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BasicIconButton
import aktual.core.ui.ButtonShape
import aktual.core.ui.ChipSize
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.LocalPrivacyEnabled
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RounderCardShape
import aktual.core.ui.bareIconButton
import aktual.core.ui.card
import aktual.core.ui.formattedString
import aktual.core.ui.redacted
import aktual.core.ui.tabular
import aktual.core.ui.tonalIconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.Center
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

internal val CardPadding = Dimens.Huge

private val DotSlot = 8.dp
private val DotGap = Dimens.VeryLarge

// How far a row's text sits past the card padding, to make room for its sync dot
internal val DotIndent = DotSlot + DotGap

private val TonalButtonSize = 28.dp
private val TonalIconSize = 18.dp

@Composable
internal fun HomeCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier =
      modifier.fillMaxWidth().card(colors, RounderCardShape).padding(vertical = CardPadding),
    content = content,
  )
}

@Composable
internal fun CardTitle(text: String, modifier: Modifier = Modifier) =
  Text(
    modifier = modifier.semantics { heading() },
    text = text,
    style = typography.bodyLarge,
    fontWeight = SemiBold,
    color = colors.textTertiary,
    maxLines = 1,
    overflow = Ellipsis,
  )

// Stands in while reordering for a card that has nothing to show, so it's clear what's being moved
@Composable
internal fun HiddenCard(message: String, modifier: Modifier = Modifier) {
  HomeCard(modifier = modifier) {
    Text(
      modifier = Modifier.padding(horizontal = CardPadding),
      text = message,
      style = typography.bodyMedium,
      color = colors.textTertiary,
    )
  }
}

// A link with a chevron for card headers, small enough not to stretch them like a button would
@Composable
internal fun CardLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier =
      modifier
        .heightIn(min = 24.dp)
        .clip(ChipSize.Small.shape)
        .background(colors.buttonNormalBackgroundHover, ChipSize.Small.shape)
        .clickable(role = Button, onClick = onClick)
        .padding(start = Dimens.Large, end = Dimens.Medium),
    horizontalArrangement = Arrangement.spacedBy(Dimens.Small),
    verticalAlignment = CenterVertically,
  ) {
    Text(text = text, style = typography.bodyMedium, color = colors.buttonNormalText, maxLines = 1)

    Icon(
      modifier = Modifier.size(16.dp),
      imageVector = AktualIcons.CheveronRight,
      contentDescription = text,
      tint = colors.buttonNormalText,
    )
  }
}

@Preview
@Composable
private fun PreviewCardLink(
  @PreviewParameter(CardLinkProvider::class) params: ColorParams<String>,
) =
  PreviewWithColorParams(params) {
    CardLink(modifier = Modifier.padding(Dimens.Large), text = this, onClick = {})
  }

private class CardLinkProvider :
  ColorParamsProvider<String>("See all", "Manage", "A much longer link label")

// Screen readers tend to skip a leading minus sign, so negative amounts spell it out
@Composable
internal fun AmountText(
  amount: Amount,
  style: TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
  prefix: String = "",
) {
  val text = prefix + amount.formattedString()
  val spoken =
    if (amount < Zero && !LocalPrivacyEnabled.current) {
      prefix + Strings.homeAmountNegative((-amount).formattedString())
    } else {
      text
    }

  Text(
    modifier = modifier.semantics { contentDescription = spoken },
    text = text.redacted(),
    style = style.tabular(),
    fontWeight = SemiBold,
    color = color,
    maxLines = 1,
  )
}

@Composable
internal fun CardError(
  message: String,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = CardPadding),
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(20.dp),
      imageVector = AktualIcons.AlertTriangle,
      contentDescription = null,
      tint = colors.errorText,
    )

    Text(
      modifier = Modifier.weight(1f),
      text = message,
      style = typography.bodyMedium,
    )

    AktualButton(kind = Bare, text = Strings.commonRetry, onClick = { onAction(Retry) })
  }
}

// A row's sync dot, inside the card padding and level with the titles, with room after it. Takes
// the same space when there's no dot, so every row's text lines up
@Composable
internal fun RowDot(modifier: Modifier = Modifier, dot: @Composable () -> Unit) =
  Box(
    modifier = modifier.padding(start = CardPadding, end = DotGap).width(DotSlot),
    contentAlignment = Center,
  ) {
    dot()
  }

// A small tonal button in a full-size touch target, for an action on one row
@Composable
internal fun TonalRowButton(
  imageVector: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isEnabled: Boolean = true,
) {
  BasicIconButton(
    modifier = modifier,
    imageVector = imageVector,
    contentDescription = contentDescription,
    onClick = onClick,
    isEnabled = isEnabled,
    colors = { theme, state -> theme.bareIconButton(state) },
  ) {
    val tonal = colors.tonalIconButton(Idle)
    Box(
      modifier =
        Modifier.size(TonalButtonSize)
          .background(
            if (isEnabled) tonal.containerColor else tonal.disabledContainerColor,
            ButtonShape,
          ),
      contentAlignment = Center,
    ) {
      Icon(
        modifier = Modifier.size(TonalIconSize),
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = if (isEnabled) tonal.contentColor else tonal.disabledContentColor,
      )
    }
  }
}
