package aktual.budget.reports.vm.report

import aktual.budget.db.dao.DashboardDao
import aktual.budget.model.WidgetId
import aktual.budget.reports.vm.ChartDataLoader
import aktual.budget.reports.vm.DashboardSync
import aktual.budget.reports.vm.FormulaData
import aktual.budget.reports.vm.FormulaEdits
import aktual.budget.reports.vm.FormulaReportMeta
import aktual.budget.reports.vm.QueryEditorData
import aktual.budget.reports.vm.QueryEditorDataLoader
import aktual.budget.reports.vm.dashboard.DashboardItemDecoder
import aktual.budget.reports.vm.rebased
import aktual.budget.reports.vm.toEdits
import aktual.budget.reports.vm.withEdits
import aktual.core.utils.flatMapLatestNotNull
import aktual.di.BudgetCoroutineScope
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.BudgetFeatureFlags
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Shows a formula card, with its settings edited as a draft which only reaches the card when saved
@Stable
@AssistedInject
class FormulaReportViewModel
internal constructor(
  @Assisted private val id: WidgetId,
  dashboardDao: DashboardDao,
  decoder: DashboardItemDecoder,
  chartDataLoader: ChartDataLoader,
  queryEditorDataLoader: QueryEditorDataLoader,
  private val sync: DashboardSync,
  private val budgetScope: BudgetCoroutineScope,
  flags: BudgetFeatureFlags,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val saved: StateFlow<SavedMeta> =
    dashboardDao
      .observeById(id)
      .map { widget ->
        val meta = widget?.let(decoder::decode)?.meta
        if (meta is FormulaReportMeta) SavedMeta.Found(meta) else SavedMeta.NotFound
      }
      .stateIn(viewModelScope, Eagerly, Loading)

  // Null until the card loads
  private val editing = MutableStateFlow<Editing?>(null)

  private val preview: StateFlow<FormulaData?> =
    editing
      .map { it?.run { meta.withEdits(draft) } }
      .distinctUntilChanged()
      .flatMapLatestNotNull { meta -> chartDataLoader.formula(meta).map { it as? FormulaData } }
      .stateIn(viewModelScope, Eagerly, initialValue = null)

  val state: StateFlow<FormulaReportState> =
    combine(saved, editing, preview, flags[FormulaMode].asFlow(), ::state)
      .stateIn(viewModelScope, Eagerly, Loading)

  // Null until loaded, and only loaded while something shows query conditions
  val queryEditorData: StateFlow<QueryEditorData?> =
    queryEditorDataLoader
      .load()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

  init {
    viewModelScope.launch {
      saved.collect { saved ->
        if (saved is Found) editing.update { it?.rebased(saved.meta) ?: Editing(saved.meta) }
      }
    }
  }

  private fun state(
    saved: SavedMeta,
    editing: Editing?,
    preview: FormulaData?,
    isEnabled: Boolean,
  ): FormulaReportState =
    when {
      !isEnabled -> FeatureDisabled
      saved == NotFound -> NotFound
      editing == null -> Loading
      else ->
        FormulaReportState.Loaded(
          draft = editing.draft,
          preview = preview,
          hasChanges = editing.hasChanges,
        )
    }

  // Applied to the draft as it is now, so edits made in quick succession don't overwrite each other
  fun edit(transform: (FormulaEdits) -> FormulaEdits) = editing.update {
    it?.copy(draft = transform(it.draft))
  }

  // Run in the budget's scope, so the write finishes even if the screen closes straight after. The
  // draft stops counting as changed once the card's update comes back
  fun save() {
    val editing = editing.value ?: return
    if (!editing.hasChanges) return
    log.d { "Saving formula for $id" }
    budgetScope.launch { sync.setFormula(id, editing.draft) }
  }

  fun discard() = editing.update { it?.copy(draft = it.saved) }

  // Read straight from the draft, since the state can lag behind an edit made just before leaving
  fun hasUnsavedChanges(): Boolean = saved.value is Found && editing.value?.hasChanges == true

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(BudgetScope::class)
  interface Factory : ManualViewModelAssistedFactory {
    fun create(id: WidgetId): FormulaReportViewModel
  }

  private sealed interface SavedMeta {
    data object Loading : SavedMeta

    data object NotFound : SavedMeta

    data class Found(val meta: FormulaReportMeta) : SavedMeta
  }

  // The card as last saved, and the user's version of its settings
  private data class Editing(
    val meta: FormulaReportMeta,
    val saved: FormulaEdits = meta.toEdits(),
    val draft: FormulaEdits = saved,
  ) {
    val hasChanges: Boolean = draft != saved

    fun rebased(meta: FormulaReportMeta): Editing {
      val latest = meta.toEdits()
      return Editing(meta, saved = latest, draft = draft.rebased(before = saved, after = latest))
    }
  }

  private companion object {
    const val STOP_TIMEOUT_MS = 5_000L
  }
}
