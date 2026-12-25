package aktual.core.ui

import aktual.test.setPreviewContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test

class CollapsingTopBarBehaviorTest {
  private val listState = LazyListState()

  @Test
  fun `Hides when scrolling down in a short window`() = runShort {
    // given
    setPreviewContent { Screen() }
    onNodeWithTag(BAR).assertHeightIsEqualTo(ShortBar)

    // when
    drag(-200f)

    // then
    onNodeWithTag(BAR).assertHeightIsEqualTo(0.dp)
  }

  @Test
  fun `Comes back when scrolling up partway down the list`() = runShort {
    // given
    setPreviewContent { Screen() }
    repeat(times = 3) { drag(-200f) }

    // when
    drag(100f)

    // then
    onNodeWithTag(BAR).assertHeightIsEqualTo(ShortBar)
    runOnIdle { check(listState.canScrollBackward) }
  }

  @Test
  fun `Comes back when jumping to the top`() = runShort {
    // given
    setPreviewContent { Screen() }
    repeat(times = 3) { drag(-200f) }
    onNodeWithTag(BAR).assertHeightIsEqualTo(0.dp)

    // when
    runOnIdle { listState.requestScrollToItem(0) }

    // then
    onNodeWithTag(BAR).assertHeightIsEqualTo(ShortBar)
  }

  @Test
  fun `Stays when the content is too short to scroll`() = runShort {
    // given
    setPreviewContent { Screen(rows = 2) }

    // when
    drag(-200f)

    // then
    onNodeWithTag(BAR).assertHeightIsEqualTo(ShortBar)
  }

  @Test
  fun `Scrolls normally if the bar does not use the behavior`() = runShort {
    // given
    setPreviewContent { Screen(isAttached = false) }

    // when
    drag(-200f)

    // then
    onNodeWithTag(BAR).assertHeightIsEqualTo(ShortBar)
    runOnIdle { check(listState.canScrollBackward) }
  }

  @Test
  fun `Hides over a reversed list and comes back at its top`() = runShort {
    // given
    setPreviewContent { ReversedScreen() }
    runOnIdle { listState.requestScrollToItem(20) }

    // when
    drag(-200f)

    // then
    onNodeWithTag(BAR).assertHeightIsEqualTo(0.dp)

    // when
    runOnIdle { listState.requestScrollToItem(49) }

    // then
    onNodeWithTag(BAR).assertHeightIsEqualTo(ShortBar)
  }

  @Test
  fun `Stays in a tall window`() =
    runDesktopComposeUiTest(width = 800, height = 1000) {
      // given
      setPreviewContent { Screen() }

      // when
      drag(-200f)

      // then
      onNodeWithTag(BAR).assertHeightIsEqualTo(64.dp)
      runOnIdle { check(listState.canScrollBackward) }
    }

  private fun runShort(block: suspend DesktopComposeUiTest.() -> Unit) =
    runDesktopComposeUiTest(width = 800, height = 360, block = block)

  private fun DesktopComposeUiTest.drag(y: Float) {
    onNodeWithTag(LIST).performTouchInput {
      down(center)
      repeat(times = 10) { moveBy(Offset(x = 0f, y = y / 10)) }
      // Hold still first, so it doesn't fling
      advanceEventTime(durationMillis = 500)
      up()
    }
    waitForIdle()
  }

  @Composable
  private fun Screen(rows: Int = 50, isAttached: Boolean = true) {
    val hazeState = rememberHazedTopBarState()
    Scaffold(
      topBar = {
        AktualTopAppBar(
          modifier = Modifier.testTag(BAR).hazedTopBar(hazeState, listState),
          scrollBehavior = hazeState.scrollBehavior.takeIf { isAttached },
          title = { Text("Title") },
        )
      },
    ) { innerPadding ->
      Box(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding)) {
        LazyColumn(
          modifier = Modifier.testTag(LIST).fillMaxSize(),
          state = listState,
          contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
        ) {
          items(rows) { Text("Row $it", Modifier.fillMaxWidth().height(50.dp)) }
        }
      }
    }
  }

  @Composable
  private fun ReversedScreen() {
    val hazeState = rememberHazedTopBarState()
    Scaffold(
      topBar = {
        AktualTopAppBar(
          modifier =
            Modifier.testTag(BAR)
              .hazedTopBar(
                hazeState,
                scrollOffset = { if (listState.canScrollForward) MAX_VALUE else 0f },
                movesWithBar = { false },
                scrollable = { listState },
              ),
          scrollBehavior = hazeState.scrollBehavior,
          title = { Text("Title") },
        )
      },
    ) { innerPadding ->
      LazyColumn(
        modifier = Modifier.hazedTopBarContent(hazeState, innerPadding).testTag(LIST).fillMaxSize(),
        state = listState,
        reverseLayout = true,
        contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
      ) {
        items(50) { Text("Row $it", Modifier.fillMaxWidth().height(50.dp)) }
      }
    }
  }

  private companion object {
    const val BAR = "bar"
    const val LIST = "list"
    val ShortBar = 48.dp
  }
}
