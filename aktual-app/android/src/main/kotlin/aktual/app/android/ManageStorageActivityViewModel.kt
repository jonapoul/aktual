package aktual.app.android

import aktual.app.nav.RowActionsUseCase
import aktual.core.model.RowActions
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.theme.Colors
import aktual.theme.ThemeResolver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class ManageStorageActivityViewModel(
  themeResolver: ThemeResolver,
  rowActionsUseCase: RowActionsUseCase,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val isSystemInDarkTheme = MutableStateFlow<Boolean?>(null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val theme: StateFlow<Colors?> =
    isSystemInDarkTheme
      .filterNotNull()
      .flatMapLatest { isDark -> themeResolver.activeColors(isDark) }
      .stateIn(viewModelScope, Eagerly, null)

  val rowActions: StateFlow<RowActions> = rowActionsUseCase(viewModelScope)

  fun updateSystemDarkTheme(isSystemInDarkTheme: Boolean) {
    this.isSystemInDarkTheme.update { isSystemInDarkTheme }
  }
}
