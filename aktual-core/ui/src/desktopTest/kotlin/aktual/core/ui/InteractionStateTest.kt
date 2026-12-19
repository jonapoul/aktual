package aktual.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import kotlin.test.Test

class InteractionStateTest {
  private var state: InteractionState? = null

  @Test
  fun `Pick returns the value for each state`() {
    assertThat(InteractionState.Idle.pick(1, 2, 3)).isEqualTo(1)
    assertThat(InteractionState.Hovered.pick(1, 2, 3)).isEqualTo(2)
    assertThat(InteractionState.Pressed.pick(1, 2, 3)).isEqualTo(3)
  }

  @Test
  fun `Hovering then pressing goes through each state, with pressed winning over hovered`() =
    runComposeUiTest {
      setStateContent()
      assertThat(state).isEqualTo(Idle)

      onNodeWithTag(TAG).performMouseInput { enter(center) }
      waitForIdle()
      assertThat(state).isEqualTo(Hovered)

      onNodeWithTag(TAG).performMouseInput { press() }
      waitForIdle()
      assertThat(state).isEqualTo(Pressed)

      onNodeWithTag(TAG).performMouseInput { release() }
      waitForIdle()
      assertThat(state).isEqualTo(Hovered)

      onNodeWithTag(TAG).performMouseInput { exit() }
      waitForIdle()
      assertThat(state).isEqualTo(Idle)
    }

  @Test
  fun `Hover indication fills the element only while hovered`() = runComposeUiTest {
    setContent {
      Box(
        Modifier.size(40.dp)
          .testTag(TAG)
          .clickable(interactionSource = null, indication = hoverIndication(Red), onClick = {}),
      )
    }
    assertThat(centrePixel()).isNotEqualTo(Red)

    onNodeWithTag(TAG).performMouseInput { enter(center) }
    waitForIdle()
    assertThat(centrePixel()).isEqualTo(Red)

    onNodeWithTag(TAG).performMouseInput { exit() }
    waitForIdle()
    assertThat(centrePixel()).isNotEqualTo(Red)
  }

  private fun ComposeUiTest.setStateContent() = setContent {
    val source = remember { MutableInteractionSource() }
    state = source.collectInteractionState()
    Box(
      Modifier.size(40.dp)
        .testTag(TAG)
        .clickable(interactionSource = source, indication = null, onClick = {}),
    )
  }

  private fun ComposeUiTest.centrePixel(): Color {
    val pixels = onNodeWithTag(TAG).captureToImage().toPixelMap()
    return pixels[pixels.width / 2, pixels.height / 2]
  }

  private companion object {
    const val TAG = "target"
    val Red = Color(0xFFFF0000)
  }
}
