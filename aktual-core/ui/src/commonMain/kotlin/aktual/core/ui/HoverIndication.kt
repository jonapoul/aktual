package aktual.core.ui

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.launch

/**
 * Fills the element with [hoverColor] while a mouse is over it, under its content, and leaves
 * presses to a ripple. Pass a translucent colour unless the element's background is known, since an
 * opaque one hides it. Clip the element first to fit its shape, as with a ripple
 */
@Stable fun hoverIndication(hoverColor: Color): IndicationNodeFactory = HoverIndication(hoverColor)

private class HoverIndication(private val hoverColor: Color) : IndicationNodeFactory {
  private val ripple = ripple(enableHoverIndication = false)

  override fun create(interactionSource: InteractionSource): DelegatableNode =
    HoverIndicationNode(interactionSource, hoverColor, ripple)

  override fun equals(other: Any?): Boolean =
    other is HoverIndication && other.hoverColor == hoverColor

  override fun hashCode(): Int = hoverColor.hashCode()
}

private class HoverIndicationNode(
  interactionSource: InteractionSource,
  hoverColor: Color,
  ripple: IndicationNodeFactory,
) : DelegatingNode() {
  init {
    delegate(HoverFillNode(interactionSource, hoverColor))
    delegate(ripple.create(interactionSource))
  }
}

private class HoverFillNode(
  private val interactionSource: InteractionSource,
  private val hoverColor: Color,
) : Modifier.Node(), DrawModifierNode {
  private var isHovered = false

  override fun onAttach() {
    coroutineScope.launch {
      var hovers = 0
      interactionSource.interactions.collect { interaction ->
        when (interaction) {
          is HoverInteraction.Enter -> hovers++
          is HoverInteraction.Exit -> hovers--
        }
        val hovered = hovers > 0
        if (hovered != isHovered) {
          isHovered = hovered
          invalidateDraw()
        }
      }
    }
  }

  // The collector is cancelled before it sees the Exit, e.g. when a hovered row scrolls out of a
  // lazy list, so start clean when it comes back
  override fun onDetach() {
    isHovered = false
  }

  override fun ContentDrawScope.draw() {
    if (isHovered) drawRect(hoverColor)
    drawContent()
  }
}
