package aktual.budget.navrail.ui

import aktual.account.components.PasswordWarningDialog
import aktual.budget.model.BudgetTab
import aktual.budget.navrail.vm.BudgetNavRailViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.Calendar3
import aktual.core.icons.Library
import aktual.core.icons.Reports
import aktual.core.icons.Tag
import aktual.core.icons.Tuning
import aktual.core.icons.UserGroup
import aktual.core.icons.Wallet
import aktual.core.icons.material.Home
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.ReceiptLong
import aktual.core.l10n.Strings
import aktual.core.nav.ApiKeysNavRoute
import aktual.core.nav.BankSyncNavRoute
import aktual.core.nav.BudgetEntryScope
import aktual.core.nav.BudgetNavEntryContributor
import aktual.core.nav.BudgetNavKey
import aktual.core.nav.BudgetNavRoute
import aktual.core.nav.HomeNavRoute
import aktual.core.nav.ListPayeesNavRoute
import aktual.core.nav.ListRulesNavRoute
import aktual.core.nav.ListSchedulesNavRoute
import aktual.core.nav.ListTagsNavRoute
import aktual.core.nav.NavStack
import aktual.core.nav.NavStackImpl
import aktual.core.nav.ReportsListNavRoute
import aktual.core.nav.SettingsHighlight
import aktual.core.nav.TransactionsNavRoute
import aktual.core.nav.UserAccessNavRoute
import aktual.core.nav.budgetContentKey
import aktual.core.nav.budgetTabOf
import aktual.core.nav.popTo
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AnimateScreenTransitions
import aktual.core.ui.BackHandler
import aktual.core.ui.BottomSpacing
import aktual.core.ui.HideBottomStatusBar
import aktual.core.ui.LocalNavBack
import aktual.core.ui.LocalNavDrawerOpener
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.OnAction
import aktual.core.ui.RootOverlayContent
import aktual.core.ui.SnackbarsHost
import aktual.core.ui.isCompactWidth
import aktual.core.ui.isExpandedWidth
import aktual.core.ui.rememberSnackbars
import aktual.core.ui.startNavBarBackground
import aktual.theme.LightColors
import aktual.updates.vm.NightlyUpdateState
import aktual.updates.vm.NightlyUpdateViewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@Suppress("LongMethod")
@Composable
internal fun BudgetNavRail(
  appStack: NavStack<NavKey>,
  onAction: OnAction<BudgetNavAction>,
  modifier: Modifier = Modifier,
  viewModel: BudgetNavRailViewModel = metroViewModel(),
  nightlyViewModel: NightlyUpdateViewModel = metroViewModel(),
) {
  val contributors = viewModel.budgetNavEntryContributors
  val headerState by viewModel.headerState.collectAsState()
  val accounts by viewModel.accounts.collectAsState()
  val hasUnpostedSchedules by viewModel.hasUnpostedSchedules.collectAsState()
  val nightlyUpdate by nightlyViewModel.state.collectAsState()
  val pinSidebar by viewModel.pinSidebar.collectAsState()
  // Wait for the stored start tab, so the rail doesn't open on the default first
  val startTab = viewModel.startTab.collectAsState().value ?: return

  val tabStacks = rememberTabStacks()
  val transactionsStack = tabStacks.getValue(Transactions)

  var selectedTab by rememberSaveable(stateSaver = TabSaver) { mutableStateOf(startTab) }
  var dialog by rememberSaveable { mutableStateOf<NavRailDialog?>(null) }

  val activeStack = remember(tabStacks, selectedTab) { tabStacks.getValue(selectedTab) }

  val onSelectTab: (BudgetTab) -> Unit = { tab ->
    if (tab == selectedTab) {
      val stack = tabStacks.getValue(tab)
      while (stack.size > 1) stack.removeAt(stack.lastIndex)
    } else {
      selectedTab = tab
    }
  }

  // Opened from the sidebar's account list, which replaces whatever the tab was showing
  val onOpenTransactions: (BudgetNavKey.Transactions) -> Unit = { route ->
    transactionsStack.replaceAll(route)
    selectedTab = Transactions
  }

  // Keeps whatever the tab was showing underneath, so an unsaved edit isn't lost
  val shortcut by viewModel.shortcut.collectAsState()
  SideEffect(shortcut) {
    val route = shortcut?.route ?: return@SideEffect
    val stack = tabStacks.getValue(route.tab)
    if (!stack.popTo(route)) stack.push(route)
    selectedTab = route.tab
    dialog = null
    viewModel.onShortcutOpened()
  }

  val onMenuAction: OnAction<BudgetMenuAction> = { action ->
    when (action) {
      RenameBudget -> dialog = Rename
      ExportBudget -> dialog = Export
      UploadBudget -> dialog = Upload
      OpenApiKeys -> activeStack.push(ApiKeysNavRoute)
      OpenUserAccess -> activeStack.push(UserAccessNavRoute)
      OpenNightlyUpdate -> dialog = NightlyUpdate
      OpenPasswordWarning -> dialog = PasswordWarning
      OpenSyncHistoryWarning -> dialog = SyncHistoryWarning
      is SetSidebarPinned -> viewModel.setPinSidebar(action.isPinned)
      is BudgetNavAction -> onAction(action)
    }
  }

  val sidebar: @Composable ColumnScope.(isPinned: Boolean?, close: () -> Unit) -> Unit =
    { isPinned, close ->
      BudgetSidebarContent(
        headerState = headerState,
        accounts = accounts,
        selectedTab = selectedTab,
        transactionsRoot = transactionsStack.firstOrNull().takeIf { selectedTab == Transactions },
        onSelectTab = { tab ->
          close()
          onSelectTab(tab)
        },
        onOpenTransactions = { route ->
          close()
          onOpenTransactions(route)
        },
        // Stays open, so the balances can be seen changing
        onSetPrivacyMode = viewModel::setPrivacyMode,
        onAccountsAction = viewModel::onAccountsAction,
        onAction = { action ->
          close()
          onMenuAction(action)
        },
        hasNightlyUpdate = nightlyUpdate is Available,
        isPinned = isPinned,
      )
    }

  // NavDisplay only handles back when the stack has more than one entry
  BackHandler(enabled = selectedTab != startTab && activeStack.size == 1) { selectedTab = startTab }

  val canPin = !isCompactWidth()
  BudgetNavLayout(
    contributors = contributors,
    appStack = appStack,
    activeStack = activeStack,
    selectedTab = selectedTab,
    isPinned = canPin && pinSidebar ?: isExpandedWidth(),
    canPin = canPin,
    drawerSidebar = { close -> sidebar(if (canPin) false else null, close) },
    pinnedSidebar = { sidebar(true) {} },
    modifier = modifier,
  )

  BudgetNavRailDialogs(
    budgetName = headerState.budgetName,
    dialog = dialog,
    hasUnpostedSchedules = hasUnpostedSchedules,
    nightlyUpdate = nightlyUpdate,
    onRename = viewModel::rename,
    onDismiss = { dialog = null },
    onPostSchedules = viewModel::postUnpostedSchedules,
    onDismissSchedules = viewModel::dismissUnpostedSchedules,
    onSignOut = {
      dialog = null
      onAction(SignOut)
    },
    onResetSync = { highlight ->
      dialog = null
      onAction(ResetSync(highlight))
    },
  )

  MissingBudgetDialog(onClose = { onAction(SwitchFile) })
}

private enum class NavRailDialog {
  Rename,
  Export,
  Upload,
  NightlyUpdate,
  PasswordWarning,
  SyncHistoryWarning,
}

@Composable
private fun BudgetNavRailDialogs(
  budgetName: String?,
  dialog: NavRailDialog?,
  hasUnpostedSchedules: Boolean,
  nightlyUpdate: NightlyUpdateState,
  onRename: (String) -> Unit,
  onDismiss: () -> Unit,
  onPostSchedules: () -> Unit,
  onDismissSchedules: () -> Unit,
  onSignOut: () -> Unit,
  onResetSync: (SettingsHighlight) -> Unit,
) {
  if (dialog == Rename) {
    RenameBudgetDialog(
      currentName = budgetName.orEmpty(),
      onConfirm = { name ->
        onDismiss()
        onRename(name)
      },
      onDismiss = onDismiss,
    )
  }

  // Always composed, so the save launcher outlives the dialog
  ExportBudget(isDialogOpen = dialog == Export, onDismiss = onDismiss)

  if (dialog == Upload) {
    UploadBudgetDialog(onDismiss = onDismiss)
  }

  if (dialog == NightlyUpdate && nightlyUpdate is Available) {
    NightlyUpdateDialog(state = nightlyUpdate, onDismiss = onDismiss)
  }

  if (dialog == PasswordWarning) {
    PasswordWarningDialog(onSignOut = onSignOut, onDismiss = onDismiss)
  }

  if (dialog == SyncHistoryWarning) {
    // Opens advanced settings on the reset sync item
    val highlight =
      SettingsHighlight(
        group = Strings.settingsAdvancedTroubleshooting,
        title = Strings.settingsAdvancedResetSync,
      )
    SyncHistoryWarningDialog(onResetSync = { onResetSync(highlight) }, onDismiss = onDismiss)
  }

  if (hasUnpostedSchedules) {
    UnpostedSchedulesDialog(
      onPost = onPostSchedules,
      onDismiss = onDismissSchedules,
    )
  }
}

@Composable
private fun rememberTabStacks(): ImmutableMap<BudgetTab, NavStack<BudgetNavKey>> {
  val homeStack = stackWithDefault(HomeNavRoute)
  val budgetStack = stackWithDefault(BudgetNavRoute())
  val transactionsStack = stackWithDefault(TransactionsNavRoute)
  val reportsStack = stackWithDefault(ReportsListNavRoute)
  val schedulesStack = stackWithDefault(ListSchedulesNavRoute)
  val rulesStack = stackWithDefault(ListRulesNavRoute())
  val tagsStack = stackWithDefault(ListTagsNavRoute)
  val payeesStack = stackWithDefault(ListPayeesNavRoute)
  val bankSyncStack = stackWithDefault(BankSyncNavRoute)

  return remember(
    homeStack,
    budgetStack,
    transactionsStack,
    reportsStack,
    schedulesStack,
    rulesStack,
    tagsStack,
    payeesStack,
    bankSyncStack,
  ) {
    persistentMapOf(
      BudgetTab.Home to homeStack,
      BudgetTab.Budget to budgetStack,
      BudgetTab.Transactions to transactionsStack,
      BudgetTab.Reports to reportsStack,
      BudgetTab.Schedules to schedulesStack,
      BudgetTab.Rules to rulesStack,
      BudgetTab.Tags to tagsStack,
      BudgetTab.Payees to payeesStack,
      BudgetTab.BankSync to bankSyncStack,
    )
  }
}

@Composable
private fun stackWithDefault(default: BudgetNavKey): NavStack<BudgetNavKey> =
  rememberSaveable(saver = budgetNavKeyStackSaver()) {
    NavStackImpl(appCloser = null, stack = mutableStateListOf(default))
  }

// Wide windows can pin the sidebar beside the screen, otherwise it opens as a drawer. The screen
// stays in the same place either way, so pinning only animates the sidebar in or out
@Composable
private fun BudgetNavLayout(
  contributors: ImmutableSet<BudgetNavEntryContributor>,
  appStack: NavStack<NavKey>,
  activeStack: NavStack<BudgetNavKey>,
  selectedTab: BudgetTab,
  isPinned: Boolean,
  canPin: Boolean,
  drawerSidebar: @Composable ColumnScope.(close: () -> Unit) -> Unit,
  pinnedSidebar: @Composable ColumnScope.() -> Unit,
  modifier: Modifier = Modifier,
) =
  NavDrawer(sidebar = drawerSidebar, openOnHover = canPin && !isPinned) { openDrawer, hoverModifier
    ->
    // The sidebar header already shows the budget, sync and connection state
    if (isPinned) HideBottomStatusBar()

    Row(modifier = modifier.fillMaxSize()) {
      AnimatedVisibility(
        visible = isPinned,
        enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
        exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
      ) {
        PinnedSidebar(pinnedSidebar)
      }
      CompositionLocalProvider(LocalNavDrawerOpener provides openDrawer.takeUnless { isPinned }) {
        BudgetNavDisplay(
          contributors = contributors,
          appStack = appStack,
          activeStack = activeStack,
          selectedTab = selectedTab,
          modifier =
            Modifier.weight(1f)
              .then(
                if (isPinned) {
                  // The sidebar already keeps clear of the cutout on its side
                  Modifier.consumeWindowInsets(DrawerDefaults.windowInsets.only(Start))
                } else {
                  Modifier.openOnSwipe(openDrawer).then(hoverModifier)
                },
              ),
        )
      }
    }
  }

@Composable
private fun NavDrawer(
  sidebar: @Composable ColumnScope.(close: () -> Unit) -> Unit,
  openOnHover: Boolean,
  content: @Composable (openDrawer: () -> Unit, hoverModifier: Modifier) -> Unit,
) {
  val drawerState = rememberDrawerState(initialValue = Closed)
  val scope = rememberCoroutineScope()
  var openedByHover by remember { mutableStateOf(false) }
  var sheetWidth by remember { mutableIntStateOf(0) }
  val openDrawer: () -> Unit =
    remember(drawerState, scope) {
      {
        openedByHover = false
        scope.launch { drawerState.open() }
      }
    }
  val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }
  val layoutDirection = LocalLayoutDirection.current

  val hoverModifier =
    if (openOnHover) {
      Modifier.onMouseMove(layoutDirection) { distanceFromStart ->
        if (drawerState.isClosed && distanceFromStart <= HoverEdgeWidth.toPx()) {
          openedByHover = true
          scope.launch { drawerState.open() }
        }
      }
    } else {
      Modifier
    }

  BackHandler(enabled = drawerState.isOpen) { closeDrawer() }

  // Draw the drawer from the app root so it sits above the side rail and the bottom status bar
  RootOverlayContent {
    ModalNavigationDrawer(
      modifier =
        Modifier.passTouchesThrough(!drawerState.isOpen && !drawerState.isAnimationRunning)
          .then(
            // Opened by hovering the edge, so close it again once the mouse moves away
            if (openedByHover && drawerState.isOpen) {
              Modifier.onMouseMove(layoutDirection) { distanceFromStart ->
                if (distanceFromStart > sheetWidth + HoverCloseSlack.toPx()) closeDrawer()
              }
            } else {
              Modifier
            },
          ),
      drawerState = drawerState,
      // Only allow swiping to close here. Opening is left to the content, with openOnSwipe or a
      // menu button, so horizontal gestures in the content still win
      gesturesEnabled = drawerState.isOpen,
      drawerContent = {
        BudgetDrawerSheet(modifier = Modifier.onSizeChanged { sheetWidth = it.width }) {
          sidebar(closeDrawer)
        }
      },
      content = {},
    )
  }

  content(openDrawer, hoverModifier)
}

// Watches mouse moves without consuming them, passing how far the pointer is from the start edge.
// onMove should read state rather than capture values, since changing it doesn't restart this
private fun Modifier.onMouseMove(
  layoutDirection: LayoutDirection,
  onMove: Density.(distanceFromStart: Float) -> Unit,
): Modifier =
  pointerInput(layoutDirection) {
    awaitPointerEventScope {
      while (true) {
        val event = awaitPointerEvent(Initial)
        val change = event.changes.firstOrNull()
        if ((event.type == Move || event.type == Enter) && change?.type == Mouse) {
          val x = change.position.x
          onMove(if (layoutDirection == Ltr) x else size.width - x)
        }
      }
    }
  }

private val HoverEdgeWidth = 8.dp
private val HoverCloseSlack = 24.dp

// Children see drags first, so anything in the content that handles horizontal drags consumes
// them before this does
private fun Modifier.openOnSwipe(open: () -> Unit): Modifier =
  pointerInput(open) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      if (down.type != Touch) return@awaitEachGesture
      val slop = viewConfiguration.touchSlop
      var total = Offset.Zero
      var change = down
      while (change.pressed && !change.isConsumed && total.getDistance() <= slop) {
        change =
          awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        total += change.positionChange()
      }
      if (change.pressed && !change.isConsumed && total.x > abs(total.y) * 2) {
        change.consume()
        open()
      }
    }
  }

// The drawer's drag handler catches touches even when disabled, so while closed let them through
// to the content underneath
private fun Modifier.passTouchesThrough(enabled: Boolean): Modifier =
  this then PassTouchesThroughElement(enabled)

private data class PassTouchesThroughElement(val enabled: Boolean) :
  ModifierNodeElement<PassTouchesThroughNode>() {
  override fun create() = PassTouchesThroughNode(enabled)

  override fun update(node: PassTouchesThroughNode) {
    node.enabled = enabled
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "passTouchesThrough"
    properties["enabled"] = enabled
  }
}

private class PassTouchesThroughNode(var enabled: Boolean) :
  Modifier.Node(), PointerInputModifierNode {
  override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) =
    Unit

  override fun onCancelPointerInput() = Unit

  override fun sharePointerInputWithSiblings(): Boolean = enabled
}

@Composable
private fun PinnedSidebar(sidebar: @Composable ColumnScope.() -> Unit) = Row {
  // Upstream only borders the sidebar in the light theme, where it's white like the page
  val showBorder = colors == LightColors
  val borderColor = colors.sidebarRedesignRightBorder
  ProvideSidebarColors {
    PermanentDrawerSheet(
      modifier = Modifier.width(SidebarWidth).startNavBarBackground(colors.sidebarBackground),
      drawerContainerColor = colors.sidebarBackground,
      drawerContentColor = colors.sidebarItemText,
      content = {
        sidebar()
        BottomSpacing()
      },
    )
  }
  if (showBorder) VerticalDivider(thickness = 2.dp, color = borderColor)
}

private val SidebarWidth = 300.dp

private val NoTransition = ContentTransform(targetContentEnter = None, initialContentExit = None)

@Composable
internal fun BudgetNavDisplay(
  contributors: ImmutableSet<BudgetNavEntryContributor>,
  appStack: NavStack<NavKey>,
  activeStack: NavStack<BudgetNavKey>,
  selectedTab: BudgetTab,
  modifier: Modifier = Modifier,
) {
  val snackbars = rememberSnackbars()
  CompositionLocalProvider(LocalSnackbars provides snackbars) {
    Box(modifier = modifier) {
      BudgetNavEntries(contributors, appStack, activeStack, selectedTab)
      SnackbarsHost(snackbars, Modifier.align(BottomCenter))
    }
  }
}

@Composable
private fun BudgetNavEntries(
  contributors: ImmutableSet<BudgetNavEntryContributor>,
  appStack: NavStack<NavKey>,
  activeStack: NavStack<BudgetNavKey>,
  selectedTab: BudgetTab,
) {
  NavDisplay(
    modifier = Modifier.fillMaxSize(),
    backStack = activeStack,
    onBack = { activeStack.pop() },
    transitionSpec = {
      if (
        AnimateScreenTransitions && budgetTabOf(initialState.key) == budgetTabOf(targetState.key)
      ) {
        slideIntoContainer(towards = Start) togetherWith fadeOut()
      } else {
        NoTransition
      }
    },
    popTransitionSpec = {
      if (AnimateScreenTransitions) {
        slideIntoContainer(towards = End) togetherWith fadeOut()
      } else {
        NoTransition
      }
    },
    predictivePopTransitionSpec = {
      if (AnimateScreenTransitions) {
        slideIntoContainer(towards = End) togetherWith fadeOut()
      } else {
        NoTransition
      }
    },
    entryDecorators =
      listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
        rememberNavBackDecorator(activeStack, selectedTab),
      ),
    entryProvider =
      entryProvider {
        val scope = BudgetEntryScope(selectedTab, this)
        for (contributor in contributors) {
          with(contributor) { scope.contribute(activeStack, appStack) }
        }
      },
  )
}

// Provides LocalNavBack to every entry but the stack's root. Remembered so the screen keeps its nav
// icon while it animates out
@Composable
private fun rememberNavBackDecorator(
  stack: NavStack<BudgetNavKey>,
  tab: BudgetTab,
): NavEntryDecorator<BudgetNavKey> =
  remember(stack, tab) {
    val pop: () -> Unit = { stack.pop() }
    NavEntryDecorator { entry ->
      val isRoot =
        remember(entry.contentKey) {
          stack.firstOrNull()?.let { budgetContentKey(tab, it) } == entry.contentKey
        }
      CompositionLocalProvider(LocalNavBack provides pop.takeUnless { isRoot }) { entry.Content() }
    }
  }

@Composable
internal fun BudgetTab.label(): String =
  when (this) {
    BudgetTab.Home -> Strings.homeTitle
    Budget -> Strings.commonBudget
    Transactions -> Strings.commonTransactions
    BudgetTab.Reports -> Strings.commonReports
    Schedules -> Strings.commonSchedules
    Rules -> Strings.commonRules
    Tags -> Strings.commonTags
    Payees -> Strings.payeesTitle
    BankSync -> Strings.bankSyncTitle
  }

@Stable
internal fun BudgetTab.icon(): ImageVector =
  when (this) {
    BudgetTab.Home -> MaterialIcons.Home
    Budget -> AktualIcons.Wallet
    Transactions -> MaterialIcons.ReceiptLong
    BudgetTab.Reports -> AktualIcons.Reports
    Schedules -> AktualIcons.Calendar3
    Rules -> AktualIcons.Tuning
    Tags -> AktualIcons.Tag
    Payees -> AktualIcons.UserGroup
    BankSync -> AktualIcons.Library
  }

// The sidebar has room for every tab. Transactions are reached through its account list instead
internal val SidebarTabs: ImmutableList<BudgetTab> =
  BudgetTab.entries.filterNot { it == Transactions }.toImmutableList()

private val TabSaver: Saver<BudgetTab, Int> =
  Saver(save = { it.ordinal }, restore = { BudgetTab.entries[it] })

internal fun budgetNavKeyStackSaver() =
  Saver<NavStack<BudgetNavKey>, String>(
    save = { stack -> Json.encodeToString(stack.toList()) },
    restore = { json ->
      NavStackImpl(
        appCloser = null,
        stack = mutableStateListOf<BudgetNavKey>().apply { addAll(Json.decodeFromString(json)) },
      )
    },
  )
