package aktual.budget.navrail.ui

import aktual.account.components.PasswordWarningDialog
import aktual.budget.model.BudgetTab
import aktual.budget.navrail.vm.BudgetNavRailViewModel
import aktual.budget.navrail.vm.DrawerHeaderState
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.Calendar3
import aktual.core.icons.Code
import aktual.core.icons.Cog
import aktual.core.icons.Download
import aktual.core.icons.InformationOutline
import aktual.core.icons.Key
import aktual.core.icons.Library
import aktual.core.icons.LockClosed
import aktual.core.icons.Pencil1
import aktual.core.icons.Reports
import aktual.core.icons.Tag
import aktual.core.icons.Tuning
import aktual.core.icons.Upload
import aktual.core.icons.UserGroup
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.icons.Wallet
import aktual.core.icons.material.Home
import aktual.core.icons.material.Logout
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Menu
import aktual.core.icons.material.ReceiptLong
import aktual.core.icons.material.SwapHoriz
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
import aktual.core.nav.budgetTabOf
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AnimateScreenTransitions
import aktual.core.ui.BackHandler
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParameters
import aktual.core.ui.LocalNavDrawerOpener
import aktual.core.ui.LocalPrivacyEnabled
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RootOverlayContent
import aktual.core.ui.SnackbarsHost
import aktual.core.ui.TabletPreview
import aktual.core.ui.disabled
import aktual.core.ui.isCompactWidth
import aktual.core.ui.isExpandedWidth
import aktual.core.ui.rememberSnackbars
import aktual.core.ui.startNavBarBackground
import aktual.core.ui.verticalScrollWithBar
import aktual.theme.Colors
import aktual.theme.LightColors
import aktual.updates.vm.NightlyUpdateState
import aktual.updates.vm.NightlyUpdateViewModel
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemColors
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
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
      is BudgetNavAction -> onAction(action)
    }
  }

  val sidebar: @Composable ColumnScope.(close: () -> Unit) -> Unit = { close ->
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
    )
  }

  // NavDisplay only handles back when the stack has more than one entry
  BackHandler(enabled = selectedTab != startTab && activeStack.size == 1) { selectedTab = startTab }

  if (isCompactWidth()) {
    DrawerNavLayout(
      contributors = contributors,
      appStack = appStack,
      activeStack = activeStack,
      selectedTab = selectedTab,
      sidebar = sidebar,
      modifier = modifier,
    )
  } else if (isExpandedWidth()) {
    SidebarNavLayout(
      contributors = contributors,
      appStack = appStack,
      activeStack = activeStack,
      selectedTab = selectedTab,
      sidebar = { sidebar {} },
      modifier = modifier,
    )
  } else {
    SideNavLayout(
      contributors = contributors,
      headerState = headerState,
      appStack = appStack,
      activeStack = activeStack,
      selectedTab = selectedTab,
      onSelectTab = onSelectTab,
      onSetPrivacyMode = viewModel::setPrivacyMode,
      onAction = onMenuAction,
      modifier = modifier,
    )
  }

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

@Composable
private fun DrawerNavLayout(
  contributors: ImmutableSet<BudgetNavEntryContributor>,
  appStack: NavStack<NavKey>,
  activeStack: NavStack<BudgetNavKey>,
  selectedTab: BudgetTab,
  sidebar: @Composable ColumnScope.(close: () -> Unit) -> Unit,
  modifier: Modifier = Modifier,
) {
  val drawerState = rememberDrawerState(initialValue = Closed)
  val scope = rememberCoroutineScope()
  val openDrawer: () -> Unit =
    remember(drawerState, scope) { { scope.launch { drawerState.open() } } }
  val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }

  BackHandler(enabled = drawerState.isOpen) { closeDrawer() }

  // Draw the drawer from the app root so it sits above the bottom status bar
  RootOverlayContent {
    ModalNavigationDrawer(
      modifier =
        Modifier.passTouchesThrough(!drawerState.isOpen && !drawerState.isAnimationRunning),
      drawerState = drawerState,
      // Only allow swiping to close here. Opening is handled by openOnSwipe on the content, so
      // horizontal gestures in the content still win
      gesturesEnabled = drawerState.isOpen,
      drawerContent = { BudgetDrawerSheet { sidebar(closeDrawer) } },
      content = {},
    )
  }

  CompositionLocalProvider(LocalNavDrawerOpener provides openDrawer) {
    BudgetNavDisplay(
      contributors = contributors,
      appStack = appStack,
      activeStack = activeStack,
      selectedTab = selectedTab,
      modifier = modifier.fillMaxSize().openOnSwipe(openDrawer),
    )
  }
}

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
private fun SideNavLayout(
  contributors: ImmutableSet<BudgetNavEntryContributor>,
  headerState: DrawerHeaderState,
  appStack: NavStack<NavKey>,
  activeStack: NavStack<BudgetNavKey>,
  selectedTab: BudgetTab,
  onSelectTab: (BudgetTab) -> Unit,
  onSetPrivacyMode: (Boolean) -> Unit,
  onAction: OnAction<BudgetMenuAction>,
  modifier: Modifier = Modifier,
) {
  var showMenu by remember { mutableStateOf(false) }
  Row(modifier = modifier.fillMaxSize()) {
    Box(modifier = Modifier.zIndex(1f), contentAlignment = TopStart) {
      SideNavRail(
        selectedTab = selectedTab,
        onSelectTab = onSelectTab,
        onMenuClick = { showMenu = true },
        onPasswordWarningClick =
          if (headerState.passwordNeedsUpgrade) {
            { onAction(OpenPasswordWarning) }
          } else {
            null
          },
        onSyncHistoryWarningClick =
          if (headerState.syncHistoryIsLarge) {
            { onAction(OpenSyncHistoryWarning) }
          } else {
            null
          },
      )
      BudgetMenu(
        expanded = showMenu,
        state = headerState,
        onSelectTab = onSelectTab,
        onSetPrivacyMode = onSetPrivacyMode,
        onAction = onAction,
        onDismissRequest = { showMenu = false },
        modifier = Modifier.align(TopEnd),
      )
    }
    BudgetNavDisplay(
      contributors = contributors,
      appStack = appStack,
      activeStack = activeStack,
      selectedTab = selectedTab,
      // The rail already keeps clear of the cutout on its side
      modifier =
        Modifier.weight(1f).consumeWindowInsets(NavigationRailDefaults.windowInsets.only(Start)),
    )
  }
}

// Wide windows have room to keep the drawer's content open beside the screen
@Composable
private fun SidebarNavLayout(
  contributors: ImmutableSet<BudgetNavEntryContributor>,
  appStack: NavStack<NavKey>,
  activeStack: NavStack<BudgetNavKey>,
  selectedTab: BudgetTab,
  sidebar: @Composable ColumnScope.() -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(modifier = modifier.fillMaxSize()) {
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
    BudgetNavDisplay(
      contributors = contributors,
      appStack = appStack,
      activeStack = activeStack,
      selectedTab = selectedTab,
      // The sidebar already keeps clear of the cutout on its side
      modifier = Modifier.weight(1f).consumeWindowInsets(DrawerDefaults.windowInsets.only(Start)),
    )
  }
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

@Composable
private fun SideNavRail(
  selectedTab: BudgetTab,
  onSelectTab: (BudgetTab) -> Unit,
  onMenuClick: () -> Unit,
  onPasswordWarningClick: (() -> Unit)?,
  onSyncHistoryWarningClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) = ProvideSidebarColors {
  NavigationRail(
    modifier = modifier.startNavBarBackground(colors.sidebarBackground),
    containerColor = colors.sidebarBackground,
    contentColor = colors.sidebarItemText,
  ) {
    Column(
      modifier = Modifier.verticalScrollWithBar(rememberScrollState(), contentPadding = Zero),
      horizontalAlignment = CenterHorizontally,
      verticalArrangement = spacedBy(4.dp),
    ) {
      for (tab in PrimaryTabs) {
        NavigationRailItem(
          icon = { Icon(tab.icon(), contentDescription = tab.label()) },
          label = { Text(text = tab.label(), color = LocalContentColor.current) },
          alwaysShowLabel = true,
          selected = selectedTab == tab,
          onClick = { onSelectTab(tab) },
          colors = colors.navRailItem(),
        )
      }
      NavigationRailItem(
        icon = { Icon(MaterialIcons.Menu, contentDescription = Strings.commonMenu) },
        label = { Text(text = Strings.commonMenu, color = LocalContentColor.current) },
        alwaysShowLabel = true,
        // secondary tabs are opened from the menu, so highlight it while one of those is showing
        selected = selectedTab in SecondaryTabs,
        onClick = onMenuClick,
        colors = colors.navRailItem(),
      )
      if (onPasswordWarningClick != null) {
        WarningRailItem(Strings.passwordWarningTitle, onPasswordWarningClick)
      }
      if (onSyncHistoryWarningClick != null) {
        WarningRailItem(Strings.syncHistoryWarningTitle, onSyncHistoryWarningClick)
      }
      BottomSpacing()
    }
  }
}

@Composable
private fun WarningRailItem(description: String, onClick: () -> Unit) =
  NavigationRailItem(
    icon = {
      Icon(AktualIcons.AlertTriangle, contentDescription = description, tint = colors.warningText)
    },
    label = { Text(text = Strings.commonWarning, color = colors.warningText) },
    alwaysShowLabel = true,
    selected = false,
    onClick = onClick,
    colors = colors.navRailItem(),
  )

@Stable
private fun Colors.navRailItem(): NavigationRailItemColors =
  NavigationRailItemColors(
    selectedIconColor = sidebarItemTextSelected,
    selectedTextColor = sidebarItemTextSelected,
    selectedIndicatorColor = sidebarItemBackgroundSelected,
    unselectedIconColor = sidebarItemTextSubdued,
    unselectedTextColor = sidebarItemText,
    disabledIconColor = sidebarItemText.disabled,
    disabledTextColor = sidebarItemText.disabled,
  )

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

// Less frequently used tabs, which the side rail keeps in its menu
private val SecondaryTabs: ImmutableList<BudgetTab> = persistentListOf(Payees, BankSync)

private val PrimaryTabs: ImmutableList<BudgetTab> =
  BudgetTab.entries.filterNot { it in SecondaryTabs }.toImmutableList()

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

@Suppress("LongMethod")
@Composable
private fun BudgetMenu(
  expanded: Boolean,
  state: DrawerHeaderState,
  onDismissRequest: () -> Unit,
  onSelectTab: (BudgetTab) -> Unit,
  onSetPrivacyMode: (Boolean) -> Unit,
  onAction: OnAction<BudgetMenuAction>,
  modifier: Modifier = Modifier,
) {
  val isPrivacyEnabled = LocalPrivacyEnabled.current
  Box(modifier = modifier) {
    AktualDropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
      for (tab in SecondaryTabs) {
        AktualDropdownMenuItem(
          text = tab.label(),
          leadingIcon = tab.icon(),
          onClick = {
            onDismissRequest()
            onSelectTab(tab)
          },
        )
      }
      AktualDropdownMenuItem(
        text = Strings.budgetNavMenuRenameBudget,
        leadingIcon = AktualIcons.Pencil1,
        onClick = {
          onDismissRequest()
          onAction(RenameBudget)
        },
      )
      AktualDropdownMenuItem(
        text = Strings.budgetNavMenuExportBudget,
        leadingIcon = AktualIcons.Download,
        onClick = {
          onDismissRequest()
          onAction(ExportBudget)
        },
      )
      if (state.canUpload) {
        AktualDropdownMenuItem(
          text = Strings.budgetNavMenuUploadBudget,
          leadingIcon = AktualIcons.Upload,
          onClick = {
            onDismissRequest()
            onAction(UploadBudget)
          },
        )
      }
      if (state.canManageApiKeys) {
        AktualDropdownMenuItem(
          text = Strings.commonApiKeys,
          leadingIcon = AktualIcons.Code,
          onClick = {
            onDismissRequest()
            onAction(OpenApiKeys)
          },
        )
      }
      if (state.canManageAccess) {
        AktualDropdownMenuItem(
          text = Strings.userAccessTitle,
          leadingIcon = AktualIcons.LockClosed,
          onClick = {
            onDismissRequest()
            onAction(OpenUserAccess)
          },
        )
      }
      if (state.canManageUsers) {
        AktualDropdownMenuItem(
          text = Strings.usersTitle,
          leadingIcon = AktualIcons.UserGroup,
          onClick = {
            onDismissRequest()
            onAction(OpenUsers)
          },
        )
      }
      if (state.canChangePassword) {
        AktualDropdownMenuItem(
          text = Strings.commonChangePassword,
          leadingIcon = AktualIcons.Key,
          onClick = {
            onDismissRequest()
            onAction(ChangePassword)
          },
        )
      }
      AktualDropdownMenuItem(
        text =
          if (isPrivacyEnabled) {
            Strings.budgetNavMenuPrivacyOff
          } else {
            Strings.budgetNavMenuPrivacyOn
          },
        leadingIcon = if (isPrivacyEnabled) AktualIcons.ViewHide else AktualIcons.ViewShow,
        onClick = {
          onDismissRequest()
          onSetPrivacyMode(!isPrivacyEnabled)
        },
      )
      if (state.isDemo) {
        AktualDropdownMenuItem(
          text = Strings.budgetNavMenuExitDemo,
          leadingIcon = MaterialIcons.Logout,
          onClick = {
            onDismissRequest()
            onAction(ExitDemo)
          },
        )
      } else {
        AktualDropdownMenuItem(
          text = Strings.budgetNavMenuSwitchBudget,
          leadingIcon = MaterialIcons.SwapHoriz,
          onClick = {
            onDismissRequest()
            onAction(SwitchFile)
          },
        )
        AktualDropdownMenuItem(
          text = Strings.commonSignOut,
          leadingIcon = MaterialIcons.Logout,
          onClick = {
            onDismissRequest()
            onAction(LogOut)
          },
        )
      }
      AktualDropdownMenuItem(
        text = Strings.commonSettings,
        leadingIcon = AktualIcons.Cog,
        onClick = {
          onDismissRequest()
          onAction(Settings)
        },
      )
      AktualDropdownMenuItem(
        text = Strings.commonAbout,
        leadingIcon = AktualIcons.InformationOutline,
        onClick = {
          onDismissRequest()
          onAction(About)
        },
      )
    }
  }
}

@TabletPreview
@Composable
private fun PreviewSideNavRail(@PreviewParameter(ColorParameters::class) colors: Colors) {
  PreviewWithColors(colors) {
    Row(modifier = Modifier.fillMaxSize()) {
      SideNavRail(
        selectedTab = Transactions,
        onSelectTab = {},
        onMenuClick = {},
        onPasswordWarningClick = {},
        onSyncHistoryWarningClick = null,
      )
      PreviewContent(modifier = Modifier.weight(1f))
    }
  }
}

@Composable
private fun PreviewContent(modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Center) {
    Text(text = "Content", style = typography.headlineMedium)
  }
}
