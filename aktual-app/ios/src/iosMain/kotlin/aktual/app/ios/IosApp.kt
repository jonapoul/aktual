package aktual.app.ios

import aktual.app.nav.AktualAppContent
import aktual.app.nav.AppLockContent
import aktual.app.nav.AppLockState
import aktual.app.nav.rememberBackStack
import aktual.core.ui.LoadingScreenIfNull
import aktual.core.ui.LocalStatusBar
import aktual.log
import aktual.logging.CrashReportWriter
import aktual.logging.CrashReporter
import aktual.logging.KermitFileLogger
import aktual.logging.LogPriority
import aktual.logging.LogSinks
import aktual.logging.NSLogLogger
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.zacsweers.metro.createGraph
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import platform.UIKit.UIDevice
import platform.UIKit.UIViewController

/** What the Swift app uses. It makes one of these on the main thread at launch, and keeps it. */
class IosApp {
  private val graph = createGraph<IosAppGraph>()
  private val viewModelStoreOwner = IosViewModelStoreOwner()

  init {
    val minPriority = LogPriority.VERBOSE
    with(LogSinks) {
      add(NSLogLogger(minPriority))
      add(KermitFileLogger(graph.logStorage, minPriority))
    }

    val buildConfig = graph.buildConfig
    CrashReporter(
        CrashReportWriter(
          storage = graph.logStorage,
          version = "${buildConfig.versionName} (${buildConfig.gitHash})",
          platform = with(UIDevice.currentDevice) { "$systemName $systemVersion ($model)" },
          clock = graph.clock,
        ),
      )
      .install()

    @Suppress("InjectDispatcher")
    CoroutineScope(Dispatchers.Default).launch { graph.initialiser(graph) }

    log.i(TAG) { "App started" }
    log.d(TAG) { "buildConfig = $buildConfig" }
  }

  /** Needs to be the window's root view controller, for the status bar to match the theme. */
  fun viewController(): UIViewController {
    val root = RootViewController { statusBar ->
      ComposeUIViewController(
        // Screens make room for the keyboard themselves, so don't move the whole app up as well
        configure = { onFocusBehavior = DoNothing },
      ) {
        CompositionLocalProvider(LocalStatusBar provides statusBar) { Content() }
      }
    }
    graph.appLock.start(root)
    return root
  }

  /** Pass every URL the app is opened with. Returns false if it wasn't one of ours. */
  fun onOpenUrl(url: String): Boolean = graph.openIdRedirects.onUrl(url)

  @Composable
  @Suppress("ViewModelForwarding")
  private fun Content(
    viewModel: AktualIosViewModel =
      viewModel(
        viewModelStoreOwner = viewModelStoreOwner,
        factory = graph.metroViewModelFactory,
      ),
  ) {
    val appLock = graph.appLock
    val lockState by appLock.manager.state.collectAsState()
    PrivacyCoverEffect(appLock, lockState)

    // Locking takes the app content out of composition, so hold onto its saveable state to restore
    // it when unlocked again
    val stateHolder = rememberSaveableStateHolder()
    when (lockState) {
      Unknown -> {}
      Locked -> LockedContent(viewModel, appLock)
      Unlocked ->
        stateHolder.SaveableStateProvider(UNLOCKED_CONTENT_KEY) { UnlockedContent(viewModel) }
    }
  }

  @Composable
  @Suppress("ViewModelForwarding")
  private fun UnlockedContent(viewModel: AktualIosViewModel) {
    val backStack = rememberBackStack(viewModel) ?: return
    val viewModelFactory by remember {
      graph.runLevelState.viewModelFactory()
    }
      .collectAsState(initial = null)

    LoadingScreenIfNull(viewModelFactory) { vmf ->
      CompositionLocalProvider(
        LocalViewModelStoreOwner provides viewModelStoreOwner,
        LocalMetroViewModelFactory provides vmf,
        content = { AktualAppContent(viewModel = viewModel, navStack = backStack) },
      )
    }
  }

  private companion object {
    const val TAG = "IosApp"
    const val UNLOCKED_CONTENT_KEY = "unlocked"
  }
}

// Coming back to the foreground can lock the app, so wait for the lock screen to be drawn
@Composable
private fun PrivacyCoverEffect(appLock: IosAppLock, lockState: AppLockState) {
  val isActive by appLock.isActive.collectAsState()
  LaunchedEffect(appLock, isActive, lockState) {
    if (!isActive || lockState == Unknown) return@LaunchedEffect
    repeat(2) { withFrameNanos {} }
    val isUpToDate = appLock.isActive.value && appLock.manager.state.value == lockState
    if (isUpToDate) appLock.hideCover()
  }
}

@Composable
@Suppress("ViewModelForwarding")
private fun LockedContent(viewModel: AktualIosViewModel, appLock: IosAppLock) {
  LaunchedEffect(appLock) { appLock.dismissSheets() }
  val isUnavailable by appLock.manager.isUnavailable.collectAsState()
  val scope = rememberCoroutineScope()
  AppLockContent(
    viewModel = viewModel,
    isUnavailable = isUnavailable,
    // iOS fills in the prompt itself, from the authenticator's reason
    onUnlock = { scope.launch { appLock.unlock() } },
    onDisable = appLock.manager::disable,
  )
}
