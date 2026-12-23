package aktual.app.nav

import aktual.core.nav.BudgetNavRailNavRoute
import aktual.core.nav.LoginNavRoute
import aktual.core.nav.NavStack
import aktual.core.nav.NavStackImpl
import aktual.core.nav.popTo
import aktual.core.nav.replaceAllWithLogin
import aktual.core.ui.AktualTheme
import aktual.core.ui.BottomSpacing
import aktual.core.ui.BottomStatusBarVisibility
import aktual.core.ui.DialogBlurOverlay
import aktual.core.ui.LocalBottomBarThemeAttrs
import aktual.core.ui.LocalBottomSpacing
import aktual.core.ui.LocalBottomStatusBarVisibility
import aktual.core.ui.LocalRootOverlay
import aktual.core.ui.LocalSyncSheetOpener
import aktual.core.ui.RootOverlay
import aktual.core.ui.WithCompositionLocals
import aktual.core.ui.hazedBottomBar
import aktual.core.ui.rememberAppCloser
import aktual.core.ui.sideNavBarPadding
import aktual.crashes.dialog.CrashPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun rememberBackStack(viewModel: RootViewModel): NavStack<NavKey>? {
  // don't collectAsStateWithLifecycle, we don't have a lifecycle yet (on desktop)
  val initialRoutes by viewModel.initialRoutes.collectAsState()
  val routes = initialRoutes ?: return null
  val closer = rememberAppCloser()
  val stack = remember(viewModel) { viewModel.getOrCreateBackStack(routes) }
  return remember { NavStackImpl(closer, stack) }
}

@OptIn(ExperimentalHazeApi::class)
@Composable
fun AktualAppContent(
  viewModel: RootViewModel,
  navStack: NavStack<NavKey>,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(viewModel) {
    viewModel.tokenExpired.collect {
      navStack.replaceAllWithLogin(LoginNavRoute(sessionEnded = true))
    }
  }

  // The budget opens the shortcut, once it's on screen. Like upstream, it's dropped without one
  // open
  val shortcut by viewModel.shortcuts.pending.collectAsState()
  SideEffect(shortcut) {
    if (shortcut != null && !navStack.popTo(BudgetNavRailNavRoute)) viewModel.shortcuts.clear()
  }

  val isSystemDark = isSystemInDarkTheme()
  SideEffect(isSystemDark) { viewModel.updateSystemDarkTheme(isSystemDark) }

  val colors by viewModel.colors.collectAsStateWithLifecycle()
  val bottomBarState by viewModel.bottomBarState.collectAsStateWithLifecycle()
  val canSync by viewModel.canSync.collectAsStateWithLifecycle()
  val formatConfig by viewModel.formatConfig.collectAsStateWithLifecycle()
  val hazeConfig by viewModel.hazeConfig.collectAsStateWithLifecycle()
  val rowActions by viewModel.rowActions.collectAsStateWithLifecycle()

  val hazeState = rememberHazeState()
  val rootOverlay = remember { RootOverlay() }

  WithCompositionLocals(
    isPrivacyEnabled = formatConfig.isPrivacyEnabled,
    format = formatConfig.numberFormat,
    hideFraction = formatConfig.hideFraction,
    currency = formatConfig.currency,
    currencyPosition = formatConfig.symbolPosition,
    addCurrencySpace = formatConfig.spaceBetweenAmountAndSymbol,
    dateFormat = formatConfig.dateFormat,
    distanceUnit = formatConfig.distanceUnit,
    rowActions = rowActions,
    hazeState = hazeState,
    hazeConfig = hazeConfig,
  ) {
    AktualTheme(colors) {
      Box(modifier = modifier, contentAlignment = BottomCenter) {
        var bottomStatusBarHeight by remember { mutableStateOf(0.dp) }
        var showSyncSheet by remember { mutableStateOf(false) }
        val barVisibility = remember { BottomStatusBarVisibility() }
        val bbs = bottomBarState
        val showBottomBar = bbs is Visible && !barVisibility.isHidden
        val openSyncSheet = remember { { showSyncSheet = true } }

        CompositionLocalProvider(
          LocalBottomSpacing provides if (showBottomBar) bottomStatusBarHeight else 0.dp,
          LocalRootOverlay provides rootOverlay,
          LocalBottomStatusBarVisibility provides barVisibility,
          LocalSyncSheetOpener provides openSyncSheet.takeIf { canSync },
        ) {
          AktualNavHost(
            modifier =
              Modifier.fillMaxSize()
                .hazeSource(hazeState, inputSharing = Auto)
                .background(AktualTheme.colors.backgroundPage)
                .sideNavBarPadding()
                .consumeWindowInsets(WindowInsets.navigationBars),
            navStack = navStack,
            contributors = viewModel.navEntryContributors,
          )
        }

        DialogBlurOverlay()

        val attrs = LocalBottomBarThemeAttrs.current.current
        val bottomModifier =
          if (attrs.shouldHazeOnRootLevel) Modifier.hazedBottomBar(attrs) else Modifier
        // an empty pointer input stops clicks reaching the content underneath
        Column(modifier = bottomModifier.pointerInput(Unit) {}) {
          if (showBottomBar) {
            BottomStatusBar(
              modifier = Modifier.sideNavBarPadding().wrapContentHeight(),
              state = bbs,
              attrs = attrs,
              onMeasureHeight = { bottomStatusBarHeight = it },
              onClickSyncState = openSyncSheet,
            )
          }
          BottomSpacing()
        }

        // Closes with the budget, or when it turns out to be local-only
        SideEffect(canSync) { if (!canSync) showSyncSheet = false }
        if (showSyncSheet && canSync) {
          // Built each time the sheet opens, so it never starts from a stale state
          val syncStatus = remember { viewModel.syncStatus() }
          SyncStatusSheet(
            status = syncStatus,
            onSync = viewModel::startSync,
            onDismiss = { showSyncSheet = false },
          )
        }

        rootOverlay.Content()
        CrashPrompt(navStack)
      }
    }
  }
}
