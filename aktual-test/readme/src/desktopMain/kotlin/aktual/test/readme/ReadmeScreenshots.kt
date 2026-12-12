package aktual.test.readme

import aktual.app.nav.BottomStatusBar
import aktual.budget.model.SyncState.Inactive
import aktual.core.model.PingState.Success
import aktual.core.ui.BottomBarState.Visible
import aktual.core.ui.BottomSpacing
import aktual.core.ui.DialogBlurOverlay
import aktual.core.ui.LocalBottomBarThemeAttrs
import aktual.core.ui.LocalBottomSpacing
import aktual.core.ui.LocalHazeState
import aktual.core.ui.LocalNavDrawerOpener
import aktual.core.ui.LocalRootOverlay
import aktual.core.ui.RootOverlay
import aktual.core.ui.hazedBottomBar
import aktual.test.screenshot
import aktual.theme.Colors
import aktual.theme.DarkColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Alignment.Companion.TopCenter
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import java.io.File

/**
 * Renders [content] as `docs/img/<name>.png` for the root README. Only runs through the
 * `readmeScreenshots` task, which passes the output dir. [showBottomBar] draws the app's bottom
 * status bar over the content like the app does, with [budgetName] for screens inside a budget.
 * Those also get the nav drawer's menu button, if the screen shows one.
 */
fun readmeScreenshot(
  name: String,
  budgetName: String? = null,
  showBottomBar: Boolean = budgetName != null,
  colors: Colors = DarkColors,
  interact: ComposeUiTest.() -> Unit = {},
  content: @Composable () -> Unit,
) {
  val dir = System.getProperty(OUTPUT_DIR_PROPERTY)
  requireNotNull(dir) { "Run README screenshots with the readmeScreenshots task" }
  screenshot(
    name = name,
    colors = colors,
    widthDp = WIDTH_DP,
    heightDp = HEIGHT_DP,
    density = DENSITY,
    interact = interact,
    outputDir = File(dir),
    tolerance = TOLERANCE,
  ) {
    WithSystemBarInsets { AppRoot(budgetName, showBottomBar, content) }
  }
}

// Like the app's root: content as the haze source, the blur behind dialogs and sheets, the bottom
// status bar, then anything drawn above everything else, e.g. the docked keypad. The phone's own
// bars go on top of it all
@Composable
private fun AppRoot(budgetName: String?, showBottomBar: Boolean, content: @Composable () -> Unit) {
  val hazeState = LocalHazeState.current
  val overlay = remember { RootOverlay() }
  val openDrawer: (() -> Unit)? = budgetName?.let { {} }
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = BottomCenter) {
    var barHeight by remember { mutableStateOf(0.dp) }
    CompositionLocalProvider(
      LocalBottomSpacing provides barHeight,
      LocalNavDrawerOpener provides openDrawer,
      LocalRootOverlay provides overlay,
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .hazeSource(hazeState)
            .consumeWindowInsets(WindowInsets.navigationBars),
        content = { content() },
      )
    }

    DialogBlurOverlay()

    val attrs = LocalBottomBarThemeAttrs.current.current
    Column(modifier = Modifier.hazedBottomBar(attrs)) {
      if (showBottomBar) {
        BottomStatusBar(
          modifier = Modifier.fillMaxWidth(),
          state = Visible(Success, syncState = budgetName?.let { Inactive }, budgetName),
          attrs = attrs,
          onClickSyncState = {},
          onMeasureHeight = { barHeight = it },
        )
      }
      BottomSpacing()
    }

    overlay.Content()

    StatusBar(modifier = Modifier.align(TopCenter))
    NavigationBar()
  }
}

private const val OUTPUT_DIR_PROPERTY = "aktual.readme.dir"

// 600x1320 px, matching the old device captures
private const val WIDTH_DP = 400
private const val HEIGHT_DP = 880
private const val DENSITY = 1.5f

// Highest channel difference to ignore, so anti-aliasing noise between machines isn't a change
private const val TOLERANCE = 8
