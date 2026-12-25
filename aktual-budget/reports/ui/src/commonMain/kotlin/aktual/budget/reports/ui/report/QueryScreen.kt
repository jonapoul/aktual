package aktual.budget.reports.ui.report

import aktual.budget.reports.ui.Tags
import aktual.budget.reports.ui.dashboard.NameDialog
import aktual.budget.reports.vm.FormulaQuery
import aktual.budget.reports.vm.QueryEditorData
import aktual.budget.reports.vm.TimeFrame
import aktual.budget.rules.components.ConditionsEditor
import aktual.core.icons.AktualIcons
import aktual.core.icons.Calendar3
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BackHandler
import aktual.core.ui.BasicIconButton
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardShape
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.IconButtonColorProvider
import aktual.core.ui.LoadingScreen
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SectionLabel
import aktual.core.ui.SettingRow
import aktual.core.ui.bareIconButton
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList

// Edits one query of the draft in place, so back keeps the changes until the report is saved
@Composable
internal fun QueryScreen(
  name: String,
  query: FormulaQuery,
  data: QueryEditorData?,
  isNameFree: (String) -> Boolean,
  onChange: (FormulaQuery) -> Unit,
  onRename: (String) -> Unit,
  onDelete: () -> Unit,
  onClose: () -> Unit,
) {
  var dialog by rememberSaveable { mutableStateOf<QueryDialog?>(null) }
  BackHandler(onBack = onClose)
  QueryScaffold(
    name = name,
    query = query,
    data = data,
    onChange = onChange,
    onRename = { dialog = Rename },
    onDelete = { dialog = Delete },
    onBack = onClose,
  )

  when (dialog) {
    Rename -> {
      NameDialog(
        title = Strings.reportsFormulaQueryRename,
        placeholder = Strings.reportsFormulaQueryName,
        confirmText = Strings.commonRename,
        initialName = name,
        capitalization = None,
        isValid = { it == name || isNameFree(it) },
        onDismiss = { dialog = null },
        onConfirm = { newName ->
          dialog = null
          if (newName != name) onRename(newName)
        },
      )
    }
    Delete -> {
      DeleteQueryDialog(
        name = name,
        onConfirm = {
          dialog = null
          onDelete()
        },
        onDismiss = { dialog = null },
      )
    }
    null -> {}
  }
}

private enum class QueryDialog {
  Rename,
  Delete,
}

@Composable
private fun DeleteQueryDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) =
  AktualAlertDialog(
    title = Strings.commonDeleteTitle(name),
    highlight = colors.errorText,
    onDismissRequest = onDismiss,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onDismiss)
      DialogTextButton(
        modifier = Modifier.testTag(Tags.ConfirmDeleteQuery),
        kind = Destructive,
        text = Strings.commonDelete,
        onClick = onConfirm,
      )
    },
    content = {},
  )

private val DELETE_COLORS = IconButtonColorProvider { colors, state ->
  colors.bareIconButton(state).copy(contentColor = colors.errorText)
}

@Composable
internal fun QueryScaffold(
  name: String,
  query: FormulaQuery,
  data: QueryEditorData?,
  onChange: (FormulaQuery) -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
  onBack: () -> Unit,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()
  Scaffold(
    modifier = Modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton(onClick = onBack) },
        title = { Text(text = name) },
        actions = {
          AktualIconButton(
            modifier = Modifier.testTag(Tags.RenameQuery),
            imageVector = AktualIcons.Pencil1,
            contentDescription = Strings.reportsFormulaQueryRename,
            onClick = onRename,
          )
          BasicIconButton(
            modifier = Modifier.padding(end = 4.dp).testTag(Tags.DeleteQuery),
            imageVector = AktualIcons.Trash,
            contentDescription = Strings.reportsFormulaQueryDelete,
            colors = DELETE_COLORS,
            onClick = onDelete,
          )
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()
      if (data == null) {
        LoadingScreen(Modifier.padding(innerPadding))
      } else {
        QueryContent(
          modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
          scrollState = scrollState,
          contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
          query = query,
          data = data,
          onChange = onChange,
        )
      }
    }
  }
}

@Composable
private fun QueryContent(
  query: FormulaQuery,
  data: QueryEditorData,
  scrollState: ScrollState,
  contentPadding: PaddingValues,
  onChange: (FormulaQuery) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showTimeFrame by rememberSaveable { mutableStateOf(false) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScrollWithBar(scrollState, contentPadding)
        .padding(contentPadding)
        .limitContentWidth()
        .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Medium),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryHuge),
  ) {
    ConditionsEditor(
      conditions = query.conditions.toImmutableList(),
      conditionsOp = if (query.conditionsOp == Or) Or else And,
      data = data,
      onChange = { conditions, op ->
        onChange(query.copy(conditions = conditions, conditionsOp = op))
      },
    )

    Column {
      SectionLabel(Strings.reportsFormulaQueryTimeFrame)
      TimeFrameRow(timeFrame = query.timeFrame, onClick = { showTimeFrame = true })
    }

    BottomSpacing()
  }

  if (showTimeFrame) {
    TimeFrameSheet(
      timeFrame = query.timeFrame,
      data = data,
      onChange = { timeFrame -> onChange(query.copy(timeFrame = timeFrame)) },
      onDismiss = { showTimeFrame = false },
    )
  }
}

@Composable
internal fun TimeFrameRow(timeFrame: TimeFrame?, onClick: () -> Unit) =
  Box(modifier = Modifier.clip(CardShape).background(colors.background)) {
    SettingRow(modifier = Modifier.testTag(Tags.TimeFrameRow), onClick = onClick) {
      Icon(
        modifier = Modifier.size(20.dp),
        imageVector = AktualIcons.Calendar3,
        contentDescription = null,
        tint = colors.tableHeaderText,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = (timeFrame?.mode ?: Full).label(),
          style = typography.bodyLarge,
          color = colors.tableText,
        )
        if (timeFrame != null && timeFrame.hasMonths()) {
          Text(
            text = timeFrame.label(),
            style = typography.bodySmall,
            color = colors.tableHeaderText,
          )
        }
      }
    }
  }

@PortraitPreview
@Composable
private fun PreviewQueryScaffold(
  @PreviewParameter(QueryProvider::class) params: ColorParams<FormulaQuery>,
) =
  PreviewWithColorParams(params) {
    QueryScaffold(
      name = "groceries",
      query = this,
      data = PREVIEW_QUERY_DATA,
      onChange = {},
      onRename = {},
      onDelete = {},
      onBack = {},
    )
  }

private class QueryProvider :
  ColorParamsProvider<FormulaQuery>(
    "Groceries" to PREVIEW_FORMULA_META.queries.getValue("groceries"),
    "Income" to PREVIEW_FORMULA_META.queries.getValue("income"),
    "Empty" to FormulaQuery(conditions = emptyList(), conditionsOp = And, timeFrame = null),
  )
