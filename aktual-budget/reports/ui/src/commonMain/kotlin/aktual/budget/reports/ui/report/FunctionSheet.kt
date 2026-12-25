package aktual.budget.reports.ui.report

import aktual.budget.formula.FunctionCategory
import aktual.budget.formula.functionNames
import aktual.budget.reports.ui.Tags
import aktual.core.icons.AktualIcons
import aktual.core.icons.SearchAlternate
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTextField
import aktual.core.ui.BottomSheetIcon
import aktual.core.ui.BottomSheetListItem
import aktual.core.ui.BottomSheetMessage
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.SectionLabel
import aktual.core.ui.scrollbar
import aktual.theme.Colors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter

// Lists every function formulas can use, and closes once one is picked
@Composable
internal fun FunctionSheet(onSelect: (String) -> Unit, onDismiss: () -> Unit) =
  HostedSheet(onDismiss = onDismiss) {
    FunctionPicker(onSelect = { name -> close { onSelect(name) } })
  }

@Composable
private fun FunctionPicker(onSelect: (String) -> Unit) = Column {
  val search = rememberTextFieldState()
  val query = search.text.toString().trim()
  val functions = remember { functionNames() }
  val matches =
    remember(query) {
      functions
        .mapValues { [_, names] -> names.filter { it.contains(query, ignoreCase = true) } }
        .filterValues { it.isNotEmpty() }
    }

  AktualTextField(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = Dimens.Huge, vertical = Dimens.Large)
        .testTag(Tags.FunctionSearch),
    state = search,
    placeholderText = Strings.commonSearch,
    singleLine = true,
    clearable = true,
    leadingIcon = { BottomSheetIcon(AktualIcons.SearchAlternate) },
    keyboardOptions =
      KeyboardOptions(capitalization = None, autoCorrectEnabled = false, imeAction = Search),
  )

  if (matches.isEmpty()) BottomSheetMessage(Strings.searchNoResults)

  val listState = rememberLazyListState()
  LazyColumn(modifier = Modifier.scrollbar(listState), state = listState) {
    matches.forEach { [category, names] ->
      item(key = category) {
        SectionLabel(
          modifier =
            Modifier.animateItem()
              .padding(start = Dimens.VeryLarge, end = Dimens.VeryLarge, top = Dimens.Huge),
          text = category.label(),
        )
      }
      items(names, key = { it }) { name ->
        BottomSheetListItem(
          modifier = Modifier.animateItem(),
          label = "$name()",
          onClick = { onSelect(name) },
        )
      }
    }
  }
}

@Composable
private fun FunctionCategory.label(): String =
  when (this) {
    BudgetData -> Strings.reportsFormulaQueries
    Logic -> Strings.reportsFormulaEditorFunctionsLogic
    Maths -> Strings.reportsFormulaEditorFunctionsMath
    Words -> Strings.reportsFormulaQueryText
    Dates -> Strings.commonDates
    Finance -> Strings.reportsFormulaEditorFunctionsFinance
    Lookup -> Strings.reportsFormulaEditorFunctionsLookup
    Info -> Strings.reportsFormulaEditorFunctionsInfo
  }

@PortraitPreview
@Composable
private fun PreviewFunctionPicker(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { FunctionPicker(onSelect = {}) }
