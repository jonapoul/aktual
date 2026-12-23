package aktual.budget.navrail.vm

import aktual.budget.model.BudgetTab
import aktual.budget.model.DbMetadataKey.Companion.SidebarAccountsOpenState
import aktual.budget.schedules.domain.UnpostedSchedules
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.nav.BudgetNavEntryContributor
import aktual.core.nav.BudgetShortcut
import aktual.core.nav.BudgetShortcuts
import aktual.core.utils.runSuspendCatching
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.AppPreferences
import aktual.prefs.BudgetFormatPreferences
import aktual.prefs.SystemUiPreferences
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@Suppress("LongParameterList") // Injected
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class BudgetNavRailViewModel
internal constructor(
  contributors: Set<BudgetNavEntryContributor>,
  private val localPreferences: BudgetLocalPreferences,
  private val renamer: BudgetRenamer,
  headerLoader: DrawerHeaderLoader,
  accountsLoader: DrawerAccountsLoader,
  private val formatPreferences: BudgetFormatPreferences,
  private val unpostedSchedules: UnpostedSchedules,
  systemUiPreferences: SystemUiPreferences,
  private val appPreferences: AppPreferences,
  private val shortcuts: BudgetShortcuts,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  val budgetNavEntryContributors: ImmutableSet<BudgetNavEntryContributor> =
    contributors.toImmutableSet()

  val headerState: StateFlow<DrawerHeaderState> = headerLoader.launchIn(viewModelScope)

  // Null until the stored value loads
  val startTab: StateFlow<BudgetTab?> =
    systemUiPreferences.startTab.asFlow().stateIn(viewModelScope, Eagerly, initialValue = null)

  // Null until the user picks, so the layout uses its default for the window width
  val pinSidebar: StateFlow<Boolean?> =
    appPreferences.pinSidebar.asFlow().stateIn(viewModelScope, Eagerly, initialValue = null)

  private val search = MutableStateFlow<String?>(null)

  private val openSections = localPreferences.observe(SidebarAccountsOpenState)

  val accounts: StateFlow<SidebarAccountsState> =
    combine(accountsLoader.observe(), search, openSections) { accounts, search, openSections ->
        SidebarAccountsState(
          accounts = accounts.filter(search.orEmpty()),
          search = search,
          openSections = openSections.orEmpty().toImmutableMap(),
          toggleableSections = accounts.toggleableSections(),
        )
      }
      .stateIn(viewModelScope, Eagerly, initialValue = SidebarAccountsState())

  val hasUnpostedSchedules: StateFlow<Boolean> = unpostedSchedules.hasUnposted

  // Null unless the user picked one from the home screen
  val shortcut: StateFlow<BudgetShortcut?> = shortcuts.pending

  fun onAccountsAction(action: SidebarAccountsAction) {
    when (action) {
      is ToggleSection -> {
        val isOpen = accounts.value.isOpen(action.section)
        saveOpenSections(mapOf(action.section.key to !isOpen))
      }
      ToggleAllSections -> {
        val state = accounts.value
        val open = !state.allOpen
        saveOpenSections(state.toggleableSections.associate { it.key to open })
      }
      is Search -> search.update { action.query }
    }
  }

  private fun saveOpenSections(changes: Map<String, Boolean>) {
    localPreferences.update { metadata ->
      val current = metadata[SidebarAccountsOpenState].orEmpty()
      metadata.set(SidebarAccountsOpenState, current + changes)
    }
  }

  fun onShortcutOpened() = shortcuts.clear()

  fun postUnpostedSchedules() = unpostedSchedules.post()

  fun dismissUnpostedSchedules() = unpostedSchedules.dismiss()

  fun setPrivacyMode(isEnabled: Boolean) {
    viewModelScope.launch { formatPreferences.isPrivacyEnabled.set(isEnabled) }
  }

  fun setPinSidebar(isPinned: Boolean) {
    viewModelScope.launch { appPreferences.pinSidebar.set(isPinned) }
  }

  fun rename(name: String) {
    viewModelScope.launch {
      runSuspendCatching { renamer.rename(name) }
        .onFailure { e -> log.e(TAG, e) { "Failed renaming budget" } }
    }
  }

  private companion object {
    const val TAG = "BudgetNavRailViewModel"
  }
}
