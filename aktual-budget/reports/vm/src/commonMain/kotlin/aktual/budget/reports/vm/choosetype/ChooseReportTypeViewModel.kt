package aktual.budget.reports.vm.choosetype

import aktual.budget.db.DbJson
import aktual.budget.model.DashboardPageId
import aktual.budget.model.WidgetId
import aktual.budget.model.WidgetType
import aktual.budget.reports.vm.DashboardSync
import aktual.budget.reports.vm.SummaryReportMeta
import aktual.budget.reports.vm.enabledTypes
import aktual.budget.reports.vm.featureFlag
import aktual.core.l10n.Res
import aktual.core.l10n.StringLookup
import aktual.core.l10n.reports_text_default
import aktual.core.model.Empty
import aktual.core.utils.UuidGenerator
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
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.Eagerly
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

@Stable
@AssistedInject
class ChooseReportTypeViewModel
internal constructor(
  @Assisted private val page: DashboardPageId,
  private val uuidGenerator: UuidGenerator,
  private val sync: DashboardSync,
  private val strings: StringLookup,
  flags: BudgetFeatureFlags,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private var job: Job? = null
  private val shouldNavigateChannel = Channel<ShouldNavigateEvent>()
  private val mutableDialog = MutableStateFlow<ChooseReportTypeDialog?>(null)

  val shouldNavigateEvent: Flow<ShouldNavigateEvent> = shouldNavigateChannel.receiveAsFlow()
  val dialog: StateFlow<ChooseReportTypeDialog?> = mutableDialog.asStateFlow()

  // Types behind an experimental flag are hidden while it's off, like upstream
  val types: StateFlow<ImmutableList<WidgetType>> =
    flags
      .enabledTypes()
      .map { it.toImmutableList() }
      .stateIn(
        viewModelScope,
        Eagerly,
        WidgetType.known.filter { it.featureFlag == null }.toImmutableList(),
      )

  override fun onCleared() {
    job?.cancel()
  }

  fun hideDialogs() {
    mutableDialog.update { null }
  }

  fun show(dialog: ChooseReportTypeDialog) {
    mutableDialog.update { dialog }
  }

  fun createReport(type: WidgetType) {
    if (type == Custom) {
      log.w { "Custom reports are created by NewCustomReportViewModel" }
      return
    }

    job?.cancel()
    job = viewModelScope.launch {
      val widgetId = uuidGenerator(::WidgetId)
      log.d(TAG) { "Creating $type report $widgetId on page $page" }
      sync.addWidget(widgetId, page, type, initialMeta(type))
      shouldNavigateChannel.send(ShouldNavigateEvent(widgetId))
    }
  }

  // Upstream only gives markdown and summary widgets a starting meta, the rest are left empty
  @Suppress("ElseCaseInsteadOfExhaustiveWhen")
  private suspend fun initialMeta(type: WidgetType): JsonObject =
    when (type) {
      Markdown -> buildJsonObject { put("content", strings[Res.string.reports_text_default]) }
      Summary ->
        DbJson.encodeToJsonElement(
            SummaryReportMeta.serializer(),
            SummaryReportMeta(fontSizeMode = Matched),
          )
          .jsonObject
      else -> JsonObject.Empty
    }

  value class ShouldNavigateEvent(val id: WidgetId)

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(BudgetScope::class)
  interface Factory : ManualViewModelAssistedFactory {
    fun create(page: DashboardPageId): ChooseReportTypeViewModel
  }

  private companion object {
    const val TAG = "ChooseReportTypeViewModel"
  }
}
