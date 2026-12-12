package aktual.core.ui

import aktual.test.setPreviewContent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class OverlappingImePaddingTest {
  @Test
  fun `Scroll range grows with the content`() = runComposeUiTest {
    // given
    val scrollState = ScrollState(initial = 0)
    var contentHeight by mutableStateOf(150.dp)
    setPreviewContent {
      Column(modifier = Modifier.size(100.dp).overlappingImePadding().verticalScroll(scrollState)) {
        Box(modifier = Modifier.fillMaxWidth().height(contentHeight))
      }
    }
    waitForIdle()
    assertThat(scrollState.maxValue).isEqualTo(with(density) { 50.dp.roundToPx() })

    // when
    contentHeight = 300.dp
    waitForIdle()

    // then
    assertThat(scrollState.maxValue).isEqualTo(with(density) { 200.dp.roundToPx() })
  }

  @Test
  fun `Content keeps its width while partly offscreen`() = runComposeUiTest {
    // given
    var offset by mutableStateOf(IntOffset.Zero)
    setPreviewContent {
      Box(modifier = Modifier.offset { offset }.size(100.dp).overlappingImePadding()) {
        Box(modifier = Modifier.fillMaxWidth().height(10.dp).testTag(TAG))
      }
    }
    onNodeWithTag(TAG).assertWidthIsEqualTo(100.dp)

    // when
    offset = IntOffset(x = -40, y = 0)
    waitForIdle()

    // then
    onNodeWithTag(TAG).assertWidthIsEqualTo(100.dp)
  }

  private companion object {
    const val TAG = "content"
  }
}
