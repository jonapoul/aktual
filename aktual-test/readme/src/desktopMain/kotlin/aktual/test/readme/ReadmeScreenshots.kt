package aktual.test.readme

import aktual.app.nav.BottomStatusBar
import aktual.budget.model.SyncState.Inactive
import aktual.core.model.PingState.Success
import aktual.core.ui.BottomBarState.Visible
import aktual.core.ui.LocalBottomBarThemeAttrs
import aktual.core.ui.LocalBottomSpacing
import aktual.core.ui.LocalHazeState
import aktual.core.ui.LocalRootOverlay
import aktual.core.ui.RootOverlay
import aktual.core.ui.hazedBottomBar
import aktual.test.screenshot
import aktual.theme.Colors
import aktual.theme.DarkColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import java.io.File

/**
 * Renders [content] as `docs/img/<name>.png` for the root README. Only runs through the
 * `readmeScreenshots` task, which passes the output dir. [showBottomBar] draws the app's bottom
 * status bar over the content like the app does, with [budgetName] for screens inside a budget.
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
    WithRootOverlay {
      if (showBottomBar) WithBottomStatusBar(budgetName, content) else content()
    }
  }
}

// Like the app's root, for content that draws above everything else, e.g. the docked keypad
@Composable
private fun WithRootOverlay(content: @Composable () -> Unit) {
  val overlay = remember { RootOverlay() }
  CompositionLocalProvider(LocalRootOverlay provides overlay) {
    Box(modifier = Modifier.fillMaxSize()) {
      content()
      overlay.Content()
    }
  }
}

@Composable
private fun WithBottomStatusBar(budgetName: String?, content: @Composable () -> Unit) {
  val hazeState = LocalHazeState.current
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = BottomCenter) {
    var barHeight by remember { mutableStateOf(0.dp) }
    CompositionLocalProvider(LocalBottomSpacing provides barHeight) {
      Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) { content() }
    }

    val attrs = LocalBottomBarThemeAttrs.current.current
    BottomStatusBar(
      modifier = Modifier.fillMaxWidth().hazedBottomBar(attrs),
      state = Visible(Success, syncState = budgetName?.let { Inactive }, budgetName),
      attrs = attrs,
      onClickSyncState = {},
      onMeasureHeight = { barHeight = it },
    )
  }
}

private const val OUTPUT_DIR_PROPERTY = "aktual.readme.dir"

// 600x1320 px, matching the old device captures
private const val WIDTH_DP = 400
private const val HEIGHT_DP = 880
private const val DENSITY = 1.5f

// Highest channel difference to ignore, so anti-aliasing noise between machines isn't a change
private const val TOLERANCE = 8
