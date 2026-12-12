package aktual.budget.home.ui

import aktual.budget.model.Amount
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.CheveronRight
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ChipSize
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.LocalPrivacyEnabled
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RounderCardShape
import aktual.core.ui.card
import aktual.core.ui.formattedString
import aktual.core.ui.redacted
import aktual.core.ui.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

internal val CardPadding = Dimens.Huge

// Unboxed cards draw no frame of their own, for when their container already provides one
@Composable
internal fun HomeCard(
  modifier: Modifier = Modifier,
  isBoxed: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .then(if (isBoxed) Modifier.card(colors, RounderCardShape) else Modifier)
        .padding(vertical = CardPadding),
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

// Adds a hover highlight on top of the usual ripple, for desktop and other pointer devices
@Composable
internal fun Modifier.hoverClickable(role: Role? = null, onClick: () -> Unit): Modifier {
  val interactionSource = remember { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  return background(if (isHovered) colors.backgroundHover else Transparent)
    .clickable(
      interactionSource = interactionSource,
      indication = ripple(),
      role = role,
      onClick = onClick,
    )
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
        .hoverClickable(role = Button, onClick = onClick)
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
