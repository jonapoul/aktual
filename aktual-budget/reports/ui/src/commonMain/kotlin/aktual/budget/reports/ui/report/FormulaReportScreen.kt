package aktual.budget.reports.ui.report

import aktual.budget.model.WidgetId
import aktual.budget.model.WidgetType
import aktual.budget.reports.components.FormulaChart
import aktual.budget.reports.components.PREVIEW_FORMULA_DATA
import aktual.budget.reports.components.resolveColor
import aktual.budget.reports.components.string
import aktual.budget.reports.ui.Tags
import aktual.budget.reports.ui.dashboard.NameDialog
import aktual.budget.reports.vm.FormulaData
import aktual.budget.reports.vm.FormulaEdits
import aktual.budget.reports.vm.FormulaQuery
import aktual.budget.reports.vm.QueryEditorData
import aktual.budget.reports.vm.report.FormulaReportState
import aktual.budget.reports.vm.report.FormulaReportViewModel
import aktual.budget.reports.vm.toEdits
import aktual.budget.reports.vm.withNewQuery
import aktual.budget.reports.vm.withQuery
import aktual.budget.reports.vm.withQueryRenamed
import aktual.budget.reports.vm.withoutQuery
import aktual.budget.rules.components.label
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Pylon
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BackHandler
import aktual.core.ui.BackOrDiscardButton
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardShape
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.EditFabs
import aktual.core.ui.FailureScreen
import aktual.core.ui.HazedTopBarState
import aktual.core.ui.LoadingScreen
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SettingDivider
import aktual.core.ui.SettingRow
import aktual.core.ui.disambiguated
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.switch
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

// Shows a formula card with its settings, which preview in the card until saved or reverted
@Composable
@Suppress("CyclomaticComplexMethod")
internal fun FormulaReportScreen(
  id: WidgetId,
  back: BackNavigator,
  viewModel: FormulaReportViewModel = formulaReportViewModel(id),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val queryEditorData by viewModel.queryEditorData.collectAsStateWithLifecycle()
  var page by rememberSaveable { mutableStateOf<FormulaField?>(null) }
  var queryName by rememberSaveable { mutableStateOf<String?>(null) }
  var dialog by rememberSaveable { mutableStateOf<FormulaDialog?>(null) }
  val loaded = state as? Loaded

  val leave = { if (viewModel.hasUnsavedChanges()) dialog = Discard else back() }

  val field = page
  val openQuery = queryName?.let { name -> loaded?.draft?.queries?.get(name)?.let { name to it } }
  if (field != null && loaded != null) {
    FormulaFieldScreen(
      field = field,
      initialText = loaded.draft.text(field),
      preview = loaded.preview,
      queryNames = loaded.draft.queries.keys.toImmutableList(),
      onChange = { text -> viewModel.edit { it.withText(field, text) } },
      onClose = { page = null },
    )
  } else if (openQuery != null && loaded != null) {
    val [name, query] = openQuery
    QueryScreen(
      name = name,
      query = query,
      data = queryEditorData,
      isNameFree = { it !in loaded.draft.queries },
      onChange = { changed ->
        viewModel.edit { it.withQuery(name, changed) }
      },
      onRename = { newName ->
        viewModel.edit { it.withQueryRenamed(name, newName) }
        queryName = newName
      },
      onDelete = {
        viewModel.edit { it.withoutQuery(name) }
        queryName = null
      },
      onClose = { queryName = null },
    )
  } else {
    BackHandler(enabled = loaded?.hasChanges == true) { leave() }

    FormulaReportScaffold(
      state = state,
      queryEditorData = queryEditorData,
      onAction = { action ->
        when (action) {
          Back -> leave()
          Save -> viewModel.save()
          Revert -> viewModel.discard()
          is Edit -> viewModel.edit(action.transform)
          EditName -> dialog = Name
          EditFormula -> page = Formula
          EditColorRule -> page = ColorRule
          EditFontSize -> dialog = FontSize
          is EditQuery -> queryName = action.name
          AddQuery -> dialog = NewQuery
        }
      },
    )
  }

  FormulaDialogs(
    dialog = dialog,
    loaded = loaded,
    onDiscard = {
      viewModel.discard()
      back()
    },
    onEdit = viewModel::edit,
    onAddQuery = { name ->
      queryEditorData?.let { data ->
        viewModel.edit { it.withNewQuery(name, data.currentMonth) }
        queryName = name
      }
    },
    onDismiss = { dialog = null },
  )
}

@Composable
private fun FormulaDialogs(
  dialog: FormulaDialog?,
  loaded: FormulaReportState.Loaded?,
  onDiscard: () -> Unit,
  onEdit: ((FormulaEdits) -> FormulaEdits) -> Unit,
  onAddQuery: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  when (dialog) {
    Discard -> {
      DiscardChangesDialog(
        message = Strings.reportsFormulaEditorDiscardMessage,
        onDiscard = {
          onDismiss()
          onDiscard()
        },
        onCancel = onDismiss,
      )
    }
    Name -> {
      NameDialog(
        title = Strings.reportsDashboardRenameReport,
        placeholder = Strings.reportsDashboardReportName,
        confirmText = Strings.commonSave,
        initialName = loaded?.draft?.name.orEmpty(),
        onConfirm = { name ->
          onEdit { it.copy(name = name) }
          onDismiss()
        },
        onDismiss = onDismiss,
      )
    }
    FontSize -> {
      if (loaded != null) {
        FontSizeDialog(
          initialMode = loaded.draft.fontSizeMode,
          initialSize = loaded.draft.staticFontSize,
          preview = loaded.preview,
          onApply = { mode, size ->
            onEdit { it.copy(fontSizeMode = mode, staticFontSize = size) }
            onDismiss()
          },
          onDismiss = onDismiss,
        )
      }
    }
    NewQuery -> {
      NewQueryDialog(
        queries = loaded?.draft?.queries.orEmpty().keys.toImmutableSet(),
        onConfirm = { name ->
          onDismiss()
          onAddQuery(name)
        },
        onDismiss = onDismiss,
      )
    }
    null -> {}
  }
}

@Composable
internal fun NewQueryDialog(
  queries: ImmutableSet<String>,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) =
  NameDialog(
    title = Strings.reportsFormulaQueryNew,
    placeholder = Strings.reportsFormulaQueryName,
    confirmText = Strings.commonCreate,
    capitalization = None,
    isValid = { it !in queries },
    onDismiss = onDismiss,
    onConfirm = onConfirm,
  )

private enum class FormulaDialog {
  Discard,
  Name,
  FontSize,
  NewQuery,
}

private fun FormulaEdits.text(field: FormulaField): String =
  when (field) {
    Formula -> formula
    ColorRule -> colorFormula
  }

private fun FormulaEdits.withText(field: FormulaField, text: String): FormulaEdits =
  when (field) {
    Formula -> copy(formula = text)
    ColorRule -> copy(colorFormula = text)
  }

@Composable
private fun formulaReportViewModel(id: WidgetId) =
  assistedMetroViewModel<FormulaReportViewModel, FormulaReportViewModel.Factory>(key = id.value) {
    create(id)
  }

@Composable
internal fun FormulaReportScaffold(
  state: FormulaReportState,
  onAction: (FormulaReportAction) -> Unit,
  modifier: Modifier = Modifier,
  queryEditorData: QueryEditorData? = null,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()
  val loaded = state as? Loaded

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      FormulaReportTopBar(
        loaded = loaded,
        hazeState = hazeState,
        scrollState = scrollState,
        onAction = onAction,
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()
      val contentModifier = Modifier.hazedTopBarContent(hazeState, innerPadding).fillMaxSize()
      when (state) {
        Loading -> {
          LoadingScreen(contentModifier)
        }
        NotFound -> {
          FailureScreen(
            modifier = contentModifier,
            title = Strings.reportsNotFound,
            reason = null,
            action = null,
            icon = MaterialIcons.SearchOff,
          )
        }
        FeatureDisabled -> {
          FailureScreen(
            modifier = contentModifier,
            title = Strings.reportsUnsupportedFeatureDisabled,
            reason = null,
            action = null,
            icon = AktualIcons.Pylon,
            tone = Neutral,
          )
        }
        is Loaded -> {
          Column(
            modifier =
              contentModifier
                .verticalScrollWithBar(
                  scrollState,
                  hazedTopBarContentPadding(hazeState, innerPadding),
                )
                .padding(hazedTopBarContentPadding(hazeState, innerPadding))
                .padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.VeryHuge),
          ) {
            ResultCard(preview = state.preview)
            Settings(
              draft = state.draft,
              preview = state.preview,
              names = queryEditorData?.names,
              onAction = onAction,
            )
            FabSpace(isVisible = state.hasChanges)
            BottomSpacing()
          }
        }
      }

      // Reverting keeps the screen open, unlike leaving with unsaved changes
      Column(modifier = Modifier.align(BottomCenter)) {
        EditFabs(
          saveText = Strings.commonSave,
          discardText = Strings.reportsCustomEditorRevert,
          onSave = { onAction(Save) },
          onDiscard = { onAction(Revert) },
          isSaveVisible = loaded?.hasChanges == true,
          isExpanded = scrollState.isScrollingUp(),
          saveModifier = Modifier.testTag(Tags.SaveReport),
          discardModifier = Modifier.testTag(Tags.RevertReport),
        )
        BottomSpacing()
      }
    }
  }
}

@Composable
private fun FormulaReportTopBar(
  loaded: FormulaReportState.Loaded?,
  hazeState: HazedTopBarState,
  scrollState: ScrollState,
  onAction: (FormulaReportAction) -> Unit,
) {
  val hasChanges = loaded?.hasChanges == true
  AktualTopAppBar(
    modifier = Modifier.hazedTopBar(hazeState, scrollState),
    scrollBehavior = hazeState.scrollBehavior,
    navigationIcon = {
      BackOrDiscardButton(
        modifier = Modifier.testTag(Tags.DiscardReport),
        hasChanges = hasChanges,
        discardText = Strings.commonDiscard,
        onBack = { onAction(Back) },
        onDiscard = { onAction(Back) },
      )
    },
    title = {
      Column {
        Text(
          text = loaded?.draft?.name?.takeUnless { it.isBlank() } ?: WidgetType.Formula.string(),
        )
        AnimatedVisibility(visible = hasChanges) {
          Text(
            text = Strings.reportsCustomEditorUnsaved,
            style = typography.labelMedium,
            color = colors.warningText,
          )
        }
      }
    },
  )
}

@Composable
private fun ResultCard(preview: FormulaData?) =
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(RESULT_HEIGHT)
        .background(colors.background, CardShape)
        .padding(Dimens.Large),
  ) {
    if (preview == null) {
      AktualProgressIndicator(Modifier.align(Center))
    } else {
      FormulaChart(modifier = Modifier.fillMaxSize(), data = preview)
    }
  }

@Composable
private fun Settings(
  draft: FormulaEdits,
  preview: FormulaData?,
  names: ImmutableMap<String, String>?,
  onAction: (FormulaReportAction) -> Unit,
) {
  Section(label = Strings.reportsFormulaEditorReport) {
    ValueRow(label = Strings.commonName, onClick = { onAction(EditName) }) {
      Value(
        text = draft.name.takeUnless { it.isNullOrBlank() } ?: Strings.reportsFormulaViewerNotSet,
      )
    }
    SettingDivider()
    SettingRow(onClick = { onAction(EditFormula) }) {
      Text(
        text = Strings.commonFormula,
        style = typography.bodyLarge,
        color = colors.tableText,
      )
      FormulaText(modifier = Modifier.weight(1f), formula = draft.formula)
    }
  }

  Section(label = Strings.reportsFormulaViewerAppearance) {
    ValueRow(label = Strings.reportsFormulaViewerColorRule, onClick = { onAction(EditColorRule) }) {
      val color = preview?.resolveColor()
      if (color != null) {
        Box(modifier = Modifier.size(12.dp).background(color, CircleShape))
      }
      Value(
        text = draft.colorFormula.ifBlank { Strings.reportsFormulaViewerNotSet },
        isCode = draft.colorFormula.isNotBlank(),
      )
    }
    SettingDivider()
    ValueRow(label = Strings.reportsFormulaEditorFontSize, onClick = { onAction(EditFontSize) }) {
      Value(text = fontSizeString(draft.fontSizeMode, draft.staticFontSize))
    }
    SettingDivider()
    ShowTitleRow(showTitle = draft.showTitle, onAction = onAction)
  }

  // The add button waits for the editor data, which a new query takes its month from
  Column(verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
    Section(label = Strings.reportsFormulaViewerQueries(draft.queries.size)) {
      if (draft.queries.isEmpty()) {
        SettingRow(onClick = null) {
          Text(
            modifier = Modifier.weight(1f),
            text = Strings.reportsFormulaQueriesEmpty,
            style = typography.bodyMedium,
            color = colors.tableHeaderText,
          )
        }
      }
      draft.queries.entries.forEachIndexed { index, [name, query] ->
        if (index > 0) SettingDivider()
        QueryRow(
          name = name,
          query = query,
          names = names,
          onClick = { onAction(FormulaReportAction.EditQuery(name)) },
        )
      }
    }
    AktualButton(
      kind = Tonal,
      modifier = Modifier.fillMaxWidth().testTag(Tags.AddQuery),
      icon = AktualIcons.Add,
      text = Strings.reportsFormulaQueryAdd,
      isEnabled = names != null,
      onClick = { onAction(AddQuery) },
    )
  }
}

@Composable
private fun FormulaText(formula: String, modifier: Modifier = Modifier) =
  if (formula.isBlank()) {
    Text(
      modifier = modifier,
      text = Strings.reportsFormulaViewerNotSet,
      style = typography.bodyMedium,
      color = colors.tableHeaderText,
    )
  } else {
    Text(
      modifier = modifier,
      text = formula,
      style = typography.bodyMedium.disambiguated(),
      color = colors.accentText,
      maxLines = 1,
      overflow = Ellipsis,
    )
  }

@Composable
private fun ShowTitleRow(showTitle: Boolean, onAction: (FormulaReportAction) -> Unit) {
  val toggle = { show: Boolean -> onAction(FormulaReportAction.Edit { it.copy(showTitle = show) }) }
  SettingRow(
    modifier = Modifier.testTag(Tags.ShowTitle),
    onClick = { toggle(!showTitle) },
    showChevron = false,
  ) {
    Text(
      modifier = Modifier.weight(1f),
      text = Strings.reportsFormulaEditorShowTitle,
      style = typography.bodyLarge,
      color = colors.tableText,
    )
    Switch(checked = showTitle, onCheckedChange = toggle, colors = colors.switch())
  }
}

@Composable
private fun QueryRow(
  name: String,
  query: FormulaQuery,
  names: ImmutableMap<String, String>?,
  onClick: () -> Unit,
) =
  SettingRow(modifier = Modifier.testTag(Tags.QueryRow), onClick = onClick) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = name,
        style = typography.bodyLarge.copy(fontWeight = Medium),
        color = colors.tableText,
      )
      // Entity names load separately, so the summary waits for them rather than showing ids
      if (names != null) {
        QueryDetail(text = query.conditionsSummary(names))
      }
      QueryDetail(text = query.timeFrame.label())
    }
  }

@Composable
private fun QueryDetail(text: String) =
  Text(text = text, style = typography.bodySmall, color = colors.tableHeaderText)

private val RESULT_HEIGHT = 160.dp

@PortraitPreview
@Composable
private fun PreviewFormulaReportScaffold(
  @PreviewParameter(FormulaReportProvider::class) params: ColorParams<FormulaReportState>,
) =
  PreviewWithColorParams(params) {
    FormulaReportScaffold(state = this, queryEditorData = PREVIEW_QUERY_DATA, onAction = {})
  }

private class FormulaReportProvider :
  ColorParamsProvider<FormulaReportState>(
    "Saved" to
      FormulaReportState.Loaded(
        draft = PREVIEW_FORMULA_META.toEdits(),
        preview = PREVIEW_FORMULA_DATA,
        hasChanges = false,
      ),
    "Unsaved changes" to
      FormulaReportState.Loaded(
        draft = PREVIEW_FORMULA_META.toEdits(),
        preview = PREVIEW_FORMULA_DATA,
        hasChanges = true,
      ),
    "Loading" to Loading,
    "Not found" to NotFound,
  )
