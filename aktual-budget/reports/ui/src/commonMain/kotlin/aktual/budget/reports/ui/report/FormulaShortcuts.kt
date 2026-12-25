package aktual.budget.reports.ui.report

import aktual.budget.reports.ui.Tags
import aktual.budget.reports.vm.FORMULA_THEME_PREFIX
import aktual.core.icons.AktualIcons
import aktual.core.icons.SearchAlternate
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.AnimatedFlowRowScope
import aktual.core.ui.Chip
import aktual.core.ui.ChipDefaults
import aktual.core.ui.SectionLabel
import aktual.core.ui.disambiguated
import aktual.theme.attributes
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// Chips that insert common names at the cursor, so they don't need typing on a phone keyboard
@Composable
internal fun FormulaShortcuts(
  field: FormulaField,
  text: TextFieldState,
  queryNames: ImmutableList<String>,
) {
  var showAllFunctions by rememberSaveable { mutableStateOf(false) }

  Column(verticalArrangement = spacedBy(12.dp)) {
    when (field) {
      Formula -> {
        if (queryNames.isNotEmpty()) {
          ShortcutGroup(label = Strings.reportsFormulaQueries) {
            queryNames.fastForEach { name ->
              item(key = name) {
                ShortcutChip(
                  text = "\"$name\"",
                  highlight = true,
                  onClick = { text.insert("\"$name\"") },
                )
              }
            }
          }
        }
        ShortcutGroup(label = Strings.reportsFormulaEditorFunctions) {
          FUNCTIONS.fastForEach { function ->
            item(key = function) {
              ShortcutChip(text = "$function()", onClick = { text.insertCall(function) })
            }
          }
          item { AllFunctionsChip(onClick = { showAllFunctions = true }) }
        }
      }
      ColorRule -> {
        ShortcutGroup(label = Strings.reportsFormulaEditorVariables) {
          item { ShortcutChip(text = RESULT, highlight = true, onClick = { text.insert(RESULT) }) }
        }
        val theme = colors.attributes()
        ShortcutGroup(label = Strings.reportsFormulaEditorThemeColors) {
          THEME_COLORS.fastForEach { name ->
            item(key = name) {
              val variable = "$FORMULA_THEME_PREFIX$name"
              ShortcutChip(text = variable, tint = theme[name], onClick = { text.insert(variable) })
            }
          }
        }
        ShortcutGroup(label = Strings.reportsFormulaEditorFunctions) {
          item { AllFunctionsChip(onClick = { showAllFunctions = true }) }
        }
      }
    }
  }

  if (showAllFunctions) {
    FunctionSheet(onSelect = text::insertCall, onDismiss = { showAllFunctions = false })
  }
}

@Composable
private fun AllFunctionsChip(onClick: () -> Unit) =
  ShortcutChip(
    modifier = Modifier.testTag(Tags.AllFunctions),
    text = Strings.reportsFormulaEditorFunctionsAll,
    icon = AktualIcons.SearchAlternate,
    onClick = onClick,
  )

@Composable
private fun ShortcutGroup(label: String, content: AnimatedFlowRowScope.() -> Unit) = Column {
  SectionLabel(label)
  AnimatedFlowRow(content = content)
}

@Composable
private fun ShortcutChip(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  highlight: Boolean = false,
  tint: Color? = null,
  icon: ImageVector? = null,
) {
  Chip(
    modifier = modifier.height(CHIP_HEIGHT),
    text = text,
    colors =
      ChipDefaults.colors(
        background = if (highlight) colors.accentSubtle else colors.background,
        content = tint ?: if (highlight) colors.accentSubtleText else colors.tableText,
        border = if (highlight) colors.accent else colors.border,
      ),
    textStyle = typography.labelMedium.disambiguated(),
    trailingIcon = icon,
    onClick = onClick,
  )
}

// Replaces any selected text, and puts the cursor [cursor] characters into the inserted text
private fun TextFieldState.insert(value: String, cursor: Int = value.length) = edit {
  val start = selection.min
  replace(start, selection.max, value)
  selection = TextRange(start + cursor)
}

// Leaves the cursor between the brackets, ready for the arguments
private fun TextFieldState.insertCall(function: String) =
  insert("$function()", cursor = function.length + 1)

private const val RESULT = "RESULT"
private val CHIP_HEIGHT = 36.dp

private val FUNCTIONS =
  persistentListOf(
    "QUERY",
    "QUERY_COUNT",
    "BALANCE_OF",
    "BUDGET_QUERY",
    "SUM",
    "IF",
    "ROUND",
    "ABS",
    "MIN",
    "MAX",
  )

private val THEME_COLORS =
  persistentListOf("numberPositive", "numberNegative", "numberNeutral", "warningText", "errorText")
