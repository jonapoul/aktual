package aktual.app.nav

import aktual.core.model.RowActions
import aktual.core.nav.BudgetShortcuts
import aktual.core.nav.NavEntryContributor
import aktual.core.ui.BottomBarState
import aktual.core.ui.HazeConfig
import aktual.di.BudgetGraph
import aktual.di.RunLevelState
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.theme.Colors
import aktual.theme.ThemeResolver
import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@Stable
@Suppress("AbstractClassCanBeConcreteClass", "LongParameterList")
abstract class RootViewModel(
  themeResolver: ThemeResolver,
  private val appLifecycleManager: AppLifecycleManager,
  navEntryContributors: Set<NavEntryContributor>,
  formatConfigUseCase: FormatConfigUseCase,
  hazeConfigUseCase: HazeConfigUseCase,
  rowActionsUseCase: RowActionsUseCase,
  initialRouteUseCase: InitialRouteUseCase,
  bottomBarStateUseCase: BottomBarStateUseCase,
  private val syncStatusUseCase: SyncStatusUseCase,
  internal val shortcuts: BudgetShortcuts,
  private val runLevels: RunLevelState,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  val navEntryContributors: ImmutableSet<NavEntryContributor> =
    navEntryContributors.toImmutableSet()
  val formatConfig: StateFlow<FormatConfig> = formatConfigUseCase(viewModelScope)
  val hazeConfig: StateFlow<HazeConfig> = hazeConfigUseCase(viewModelScope)
  val rowActions: StateFlow<RowActions> = rowActionsUseCase(viewModelScope)
  val initialRoutes: StateFlow<List<NavKey>?> = initialRouteUseCase(viewModelScope)
  val bottomBarState: StateFlow<BottomBarState> = bottomBarStateUseCase(viewModelScope)
  val canSync: StateFlow<Boolean> = syncStatusUseCase.canSync(viewModelScope)
  val tokenExpired: Flow<Unit> = appLifecycleManager.tokenExpired

  private var backStack: SnapshotStateList<NavKey>? = null

  private val isSystemInDarkTheme = MutableStateFlow<Boolean?>(null)

  val colors: StateFlow<Colors?> =
    isSystemInDarkTheme
      .filterNotNull()
      .flatMapLatest { isDark -> themeResolver.activeColors(isDark) }
      .stateIn(viewModelScope, Eagerly, null)

  init {
    appLifecycleManager.start(viewModelScope)
  }

  fun getOrCreateBackStack(initialRoutes: List<NavKey>): SnapshotStateList<NavKey> =
    backStack ?: initialRoutes.toMutableStateList().also { backStack = it }

  fun updateSystemDarkTheme(isSystemInDarkTheme: Boolean) {
    this.isSystemInDarkTheme.update { isSystemInDarkTheme }
  }

  fun onDestroy() = appLifecycleManager.destroy()

  // Built fresh for each opening of the sync sheet, so it never shows a cached state
  fun syncStatus(): StateFlow<SyncStatus> = syncStatusUseCase()

  fun startSync() {
    runLevels[BudgetGraph::class]?.budgetSync?.schedule()
  }
}
