package aktual.core.ui

import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.Refresh
import aktual.core.icons.Tag
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
fun FailureCard(
  title: String,
  reason: String?,
  action: FailureAction?,
  modifier: Modifier = Modifier,
  icon: ImageVector? = AktualIcons.AlertTriangle,
  tone: FailureTone = Warning,
  background: Color = colors.cardBackground,
) {
  Column(
    modifier =
      modifier
        .padding(Dimens.VeryHuge)
        .widthIn(max = MaxWidth)
        .clip(RounderCardShape)
        .background(background, RounderCardShape)
        .border(Hairline, colors.cardShadow, RounderCardShape)
        .padding(Dimens.VeryHuge),
    horizontalAlignment = CenterHorizontally,
  ) {
    if (icon != null) {
      Icon(
        modifier = Modifier.size(IconSize),
        imageVector = icon,
        tint =
          when (tone) {
            Warning -> colors.warningText
            Neutral -> colors.textTertiary
          },
        contentDescription = null,
      )

      VerticalSpacer(Dimens.Huge)
    }

    Text(
      text = title,
      color =
        when (tone) {
          Warning -> colors.warningText
          Neutral -> colors.pageText
        },
      textAlign = Center,
      fontSize = textSizes.extraLarge,
      fontWeight = Bold,
    )

    if (reason != null) {
      VerticalSpacer(Dimens.Huge)

      Text(
        text = reason,
        color =
          when (tone) {
            Warning -> colors.warningTextDark
            Neutral -> colors.textSecondary
          },
        fontSize = textSizes.large,
        textAlign = Center,
      )
    }

    if (action != null) {
      VerticalSpacer(Dimens.VeryHuge)

      AktualButton(
        kind = Primary,
        icon = action.icon,
        text = action.text(),
        isEnabled = action.enabled,
        onClick = action.onClick,
      )
    }
  }
}

@Composable
fun FailureScreen(
  title: String,
  reason: String?,
  action: FailureAction?,
  modifier: Modifier = Modifier,
  icon: ImageVector? = AktualIcons.AlertTriangle,
  tone: FailureTone = Warning,
) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Center) {
    Column(modifier = Modifier.verticalScrollWithBar()) {
      FailureCard(
        title = title,
        reason = reason,
        icon = icon,
        tone = tone,
        action = action,
        background = colors.cardBackground,
      )

      BottomSpacing()
    }
  }
}

private val MaxWidth = 480.dp
private val IconSize = 64.dp

enum class FailureTone {
  Warning,
  Neutral,
}

@Stable
data class FailureAction(
  val text: @Composable () -> String,
  val enabled: Boolean = true,
  val icon: ImageVector,
  val onClick: () -> Unit,
)

@Preview
@Composable
private fun PreviewFailureCard(
  @PreviewParameter(FailureScreenProvider::class) params: ColorParams<FailureScreenParams>,
) =
  PreviewWithColorParams(params) {
    FailureCard(
      title = title,
      reason = reason,
      action = action,
      icon = icon,
      tone = tone,
    )
  }

@PortraitPreview
@Composable
private fun PreviewFailureScreen(
  @PreviewParameter(FailureScreenProvider::class) params: ColorParams<FailureScreenParams>,
) =
  PreviewWithColorParams(params) {
    FailureScreen(
      title = title,
      reason = reason,
      action = action,
      icon = icon,
      tone = tone,
    )
  }

private data class FailureScreenParams(
  val reason: String? = null,
  val title: String = "Failed syncing the doodads",
  val action: FailureAction? =
    FailureAction(text = { "Retry" }, icon = AktualIcons.Refresh, onClick = {}),
  val icon: ImageVector? = AktualIcons.AlertTriangle,
  val tone: FailureTone = Warning,
)

private class FailureScreenProvider :
  ColorParamsProvider<FailureScreenParams>(
    FailureScreenParams(reason = "Some error"),
    FailureScreenParams(
      reason =
        "Failed to do the thing, here's a bit more text to show how it behaves when wrapping",
    ),
    FailureScreenParams(action = null),
    FailureScreenParams(
      title = "No doodads yet",
      action = FailureAction(text = { "Create new" }, icon = AktualIcons.Add, onClick = {}),
      icon = AktualIcons.Tag,
      tone = Neutral,
    ),
  )
