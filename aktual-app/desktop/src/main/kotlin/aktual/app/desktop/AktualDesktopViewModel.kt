package aktual.app.desktop

import aktual.app.nav.AppLifecycleManager
import aktual.app.nav.BottomBarStateUseCase
import aktual.app.nav.FormatConfigUseCase
import aktual.app.nav.HazeConfigUseCase
import aktual.app.nav.InitialRouteUseCase
import aktual.app.nav.RootViewModel
import aktual.app.nav.RowActionsUseCase
import aktual.app.nav.SyncStatusUseCase
import aktual.core.nav.BudgetShortcuts
import aktual.core.nav.NavEntryContributor
import aktual.di.AppScope
import aktual.di.RunLevelState
import aktual.di.ViewModelContext
import aktual.theme.ThemeResolver
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey

@Stable
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@Suppress("LongParameterList")
class AktualDesktopViewModel(
  themeResolver: ThemeResolver,
  appLifecycleManager: AppLifecycleManager,
  navEntryContributors: Set<NavEntryContributor>,
  formatConfigUseCase: FormatConfigUseCase,
  hazeConfigUseCase: HazeConfigUseCase,
  rowActionsUseCase: RowActionsUseCase,
  initialRouteUseCase: InitialRouteUseCase,
  bottomBarStateUseCase: BottomBarStateUseCase,
  syncStatusUseCase: SyncStatusUseCase,
  shortcuts: BudgetShortcuts,
  runLevels: RunLevelState,
  viewModelContext: ViewModelContext,
) :
  RootViewModel(
    themeResolver = themeResolver,
    appLifecycleManager = appLifecycleManager,
    navEntryContributors = navEntryContributors,
    formatConfigUseCase = formatConfigUseCase,
    hazeConfigUseCase = hazeConfigUseCase,
    rowActionsUseCase = rowActionsUseCase,
    initialRouteUseCase = initialRouteUseCase,
    bottomBarStateUseCase = bottomBarStateUseCase,
    syncStatusUseCase = syncStatusUseCase,
    shortcuts = shortcuts,
    runLevels = runLevels,
    viewModelContext = viewModelContext,
  )
