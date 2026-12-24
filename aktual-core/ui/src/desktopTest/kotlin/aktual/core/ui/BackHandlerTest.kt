package aktual.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class BackHandlerTest {
  private val events = mutableListOf<String>()
  private var isInnerEnabled by mutableStateOf(true)
  private val input = DirectNavigationEventInput()
  private val owner =
    object : NavigationEventDispatcherOwner {
      override val navigationEventDispatcher = NavigationEventDispatcher()
    }

  @Test
  fun `The innermost enabled handler gets the back event`() = runComposeUiTest {
    // given
    owner.navigationEventDispatcher.addInput(input)
    setContent {
      CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner) {
        BackHandler { events += "outer" }
        BackHandler(enabled = isInnerEnabled) { events += "inner" }
      }
    }

    // when
    goBack()
    isInnerEnabled = false
    goBack()

    // then
    assertThat(events).containsExactly("inner", "outer")
  }

  private fun ComposeUiTest.goBack() {
    waitForIdle()
    runOnIdle {
      input.backStarted(NavigationEvent())
      input.backCompleted()
    }
  }
}
