package aktual.prefs.components

import aktual.core.icons.AktualIcons
import aktual.core.icons.InformationOutline
import aktual.core.icons.Tuning
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AnimatedIcon
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ProvideSurfaceColor
import aktual.core.ui.RounderCardShape
import aktual.core.ui.disabledIf
import aktual.core.utils.ifNotNull
import aktual.core.utils.ifTrue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
fun BasicPreferenceItem(
  title: String,
  subtitle: String?,
  icon: ImageVector?,
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
  enabled: Boolean = true,
  includeBackground: Boolean = true,
  backgroundColor: Color? = null,
  headerStyle: TextStyle = typography.bodyLarge,
  iconTint: Color? = null,
  topRightContent: (@Composable BoxScope.() -> Unit)? = null,
  rightContent: (@Composable RowScope.() -> Unit)? = null,
  bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
  val contentColor = colors.settingsCardText.disabledIf(!enabled)
  val groupTitle = LocalPreferenceGroupTitle.current
  val shouldIncludeBackground = includeBackground && groupTitle == null
  val background =
    backgroundColor ?: colors.settingsCardBackground.takeIf { shouldIncludeBackground }

  val highlight = highlightModifier(groupTitle, title, background ?: colors.settingsCardBackground)

  Row(
    modifier =
      modifier
        .clip(RounderCardShape)
        .ifNotNull(background) { background(it, RounderCardShape) }
        .ifTrue(shouldIncludeBackground) {
          border(1.dp, colors.settingsCardBorder, RounderCardShape)
        }
        .then(highlight)
        .ifNotNull(onClick) { action ->
          clickable(enabled, onClick = action, interactionSource = interactionSource)
            .heightIn(min = MinClickableHeight)
        }
        .ifNotNull(background) { padding(Dimens.Medium) },
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = CenterVertically,
  ) {
    if (icon != null) {
      AnimatedIcon(
        modifier = Modifier.padding(start = Dimens.Large, end = Dimens.Medium).size(IconSize),
        imageVector = icon,
        contentDescription = null,
        tint = iconTint?.disabledIf(!enabled) ?: contentColor,
      )
    }

    Column(modifier = Modifier.weight(1f)) {
      Row(modifier = Modifier.fillMaxWidth().padding(Dimens.Large)) {
        Column(
          modifier = Modifier.wrapContentHeight().weight(1f),
          verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
        ) {
          Text(
            text = title,
            textAlign = Start,
            style = headerStyle,
            color = contentColor,
          )

          if (subtitle != null) {
            Text(
              text = subtitle,
              textAlign = Start,
              style = typography.labelLarge,
              color = colors.settingsCardTextSubdued.disabledIf(!enabled),
            )
          }
        }

        if (topRightContent != null) {
          Box(content = topRightContent)
        }
      }

      if (bottomContent != null) {
        if (background != null) {
          ProvideSurfaceColor(background) { Column(content = bottomContent) }
        } else {
          Column(content = bottomContent)
        }
      }
    }

    if (rightContent != null) {
      rightContent()
    }
  }
}

private val IconSize = 24.dp
private val MinClickableHeight = 52.dp

// How far a highlighted item's background moves from the card colour towards its text colour
private const val HIGHLIGHT_FRACTION = 0.15f

private const val HIGHLIGHT_FADE_MILLIS = 500

// Fades the background from [background] towards the text colour while the item with this title is
// the highlight target, and lets the highlighter scroll it into view
@Composable
internal fun highlightModifier(groupTitle: String?, title: String, background: Color): Modifier {
  val isHighlighted = isHighlightTarget(groupTitle, title)
  val animation = remember { Animatable(0f) }
  LaunchedEffect(isHighlighted) {
    val target = if (isHighlighted) HIGHLIGHT_FRACTION else 0f
    animation.animateTo(target, tween(HIGHLIGHT_FADE_MILLIS))
  }
  val requester = remember { BringIntoViewRequester() }
  if (isHighlighted) RegisterHighlight(requester)

  val fraction = animation.value
  val highlightColor = lerp(background, colors.settingsCardText, fraction)
  return Modifier.bringIntoViewRequester(requester).ifTrue(fraction > 0f) {
    background(highlightColor, RounderCardShape)
  }
}

@Composable
@ReadOnlyComposable
private fun isHighlightTarget(groupTitle: String?, title: String): Boolean =
  LocalPreferenceHighlighter.current?.matches(groupTitle, title) == true

@Composable
private fun RegisterHighlight(requester: BringIntoViewRequester) {
  val highlighter = LocalPreferenceHighlighter.current ?: return
  DisposableEffect(highlighter, requester) {
    highlighter.requester = requester
    onDispose { if (highlighter.requester === requester) highlighter.requester = null }
  }
}

@Preview
@Composable
private fun PreviewBasicPreferenceItem(
  @PreviewParameter(BasicPreferenceItemProvider::class)
  params: ColorParams<BasicPreferenceItemParams>,
) =
  PreviewWithColorParams(params) {
    BasicPreferenceItem(
      title = title,
      subtitle = subtitle,
      icon = icon,
      onClick = {},
      enabled = enabled,
      topRightContent =
        if (withAction) {
          {
            AktualIconButton(
              imageVector = AktualIcons.Tuning,
              contentDescription = null,
              onClick = {},
            )
          }
        } else {
          null
        },
    )
  }

private value class BasicPreferenceItemParams(
  val title: String,
  val subtitle: String?,
  val icon: ImageVector?,
  val enabled: Boolean = true,
  val withAction: Boolean = false,
)

private class BasicPreferenceItemProvider :
  ColorParamsProvider<BasicPreferenceItemParams>(
    "Full" to
      BasicPreferenceItemParams(
        title = "Change the doodad",
        subtitle =
          "When you change this setting, the doodad will update. This might also affect the thingybob.",
        icon = AktualIcons.InformationOutline,
        withAction = true,
      ),
    "Plain" to
      BasicPreferenceItemParams(
        title = "This one has no subtitle and no icon",
        subtitle = null,
        icon = null,
      ),
    "Disabled" to
      BasicPreferenceItemParams(
        title = "Disabled preference",
        subtitle = "This item is disabled and should appear subdued",
        icon = AktualIcons.InformationOutline,
        enabled = false,
      ),
  )
