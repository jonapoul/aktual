package aktual.app.desktop

import aktual.app.nav.AktualAppContent
import aktual.app.nav.rememberBackStack
import aktual.core.isAotTrainingRun
import aktual.core.l10n.Strings
import aktual.core.ui.LoadingScreenIfNull
import aktual.log
import aktual.logging.CrashReportWriter
import aktual.logging.CrashReporter
import aktual.logging.KermitFileLogger
import aktual.logging.LogPriority
import aktual.logging.LogSinks
import aktual.logging.TimestampedPrintStreamLogger
import aktual.prefs.components.rememberAppIconPainter
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.zacsweers.metro.createGraph
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlin.io.path.createTempDirectory
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private const val TAG = "Main"

// Matches the rounded square of the packaged desktop icons
private const val WINDOW_ICON_CORNERS = 0.22f

private val AOT_TRAINING_TIME = 10.seconds

fun main() {
  if (isAotTrainingRun()) {
    // Keep the packaging build away from the real app data
    System.setProperty("user.home", createTempDirectory("aktual-aot").toString())
  }

  val graph = createGraph<JvmAppGraph>()

  @Suppress("InjectDispatcher")
  CoroutineScope(Dispatchers.Default).launch { graph.initialiser(graph) }

  val logStorage = graph.logStorage
  val minPriority = LogPriority.VERBOSE
  with(LogSinks) {
    add(TimestampedPrintStreamLogger(System.out, graph.clock, minPriority))
    add(KermitFileLogger(logStorage, minPriority))
  }

  val buildConfig = graph.buildConfig
  CrashReporter(
      CrashReportWriter(
        storage = logStorage,
        version = "${buildConfig.versionName} (${buildConfig.gitHash})",
        platform = desktopPlatform(),
        clock = graph.clock,
      ),
    )
    .install()

  log.i(TAG) { "App started" }
  log.d(TAG) { "buildConfig = $buildConfig" }

  val viewModelStoreOwner = JvmViewModelStoreOwner()
  composeApp(graph, viewModelStoreOwner)
}

private fun desktopPlatform(): String {
  val os = System.getProperty("os.name")
  val version = System.getProperty("os.version")
  val arch = System.getProperty("os.arch")
  val java = System.getProperty("java.version")
  return "$os $version ($arch), Java $java"
}

private fun composeApp(graph: JvmAppGraph, viewModelStoreOwner: JvmViewModelStoreOwner) {
  application(exitProcessOnExit = true) {
    val windowPrefs = remember(graph) { graph.windowPreferences }
    val state =
      rememberWindowState(
        placement = remember { runBlocking { windowPrefs.placement.get() } },
        isMinimized = remember { runBlocking { windowPrefs.isMinimized.get() } },
        position = remember { runBlocking { windowPrefs.position.get() } },
        size = remember { runBlocking { windowPrefs.size.get() } },
      )

    LaunchedEffect(state) {
      snapshotFlow { listOf(state.size, state.position, state.placement, state.isMinimized) }
        .collect { windowPrefs.save(state) }
    }

    val appIcon by remember(graph) { graph.appIconController.current }.collectAsState()

    val viewModel =
      viewModel<AktualDesktopViewModel>(
        viewModelStoreOwner = viewModelStoreOwner,
        factory = graph.metroViewModelFactory,
      )

    val backStack = rememberBackStack(viewModel)
    val viewModelFactory by remember {
      graph.runLevelState.viewModelFactory()
    }
      .collectAsState(initial = null)

    if (backStack != null) {
      val keyHandler = remember { KeyboardEventHandler(backStack) }

      Window(
        title = Strings.appName,
        icon = rememberAppIconPainter(appIcon, cornerFraction = WINDOW_ICON_CORNERS),
        resizable = true,
        enabled = true,
        focusable = true,
        state = state,
        onKeyEvent = keyHandler::onKeyEvent,
        onPreviewKeyEvent = keyHandler::onPreviewKeyEvent,
        onCloseRequest = {
          log.i(TAG) { "onCloseRequest" }
          viewModel.onDestroy()
          exitApplication()
        },
      ) {
        if (isAotTrainingRun()) {
          LaunchedEffect(Unit) {
            delay(AOT_TRAINING_TIME)
            viewModel.onDestroy()
            exitApplication()
          }
        }

        LoadingScreenIfNull(viewModelFactory) { vmf ->
          CompositionLocalProvider(
            LocalViewModelStoreOwner provides viewModelStoreOwner,
            LocalMetroViewModelFactory provides vmf,
            content = { AktualAppContent(viewModel = viewModel, navStack = backStack) },
          )
        }
      }
    }
  }
}
