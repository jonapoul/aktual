package aktual.budget.transactions.ui

import aktual.budget.model.Condition
import aktual.budget.model.ConditionSet
import aktual.budget.model.Field
import aktual.budget.rules.components.ConditionSheet
import aktual.budget.rules.components.UnknownOperatorBanner
import aktual.budget.rules.components.description
import aktual.budget.rules.components.label
import aktual.budget.rules.domain.ConditionEntities
import aktual.budget.rules.domain.ConditionEntity
import aktual.budget.rules.domain.ConditionEntityLists
import aktual.budget.rules.domain.FILTER_FIELDS
import aktual.budget.rules.domain.newCondition
import aktual.budget.transactions.vm.SavedFiltersState
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Delete
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.BottomSheetListItem
import aktual.core.ui.CardColumn
import aktual.core.ui.Chip
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.Rectangle
import aktual.core.ui.SheetHost
import aktual.core.ui.rememberStableKeys
import aktual.core.ui.verticalScrollWithBar
import aktual.core.utils.capitalized
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.util.fastMap
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonPrimitive

// One chip per condition, tapped to edit and removed by its icon
@Composable
internal fun TransactionFilterChips(
  conditions: ConditionSet,
  entities: ConditionEntities?,
  saved: SavedFiltersState,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  var editing by rememberSaveable { mutableStateOf<Int?>(null) }
  var adding by rememberSaveable { mutableStateOf(false) }
  var showSaved by rememberSaveable { mutableStateOf(false) }
  var naming by rememberSaveable { mutableStateOf<FilterNaming?>(null) }
  val hasConditions = conditions.conditions.isNotEmpty()
  val names = entities?.names ?: persistentMapOf()
  val conditionKeys = rememberStableKeys(conditions.conditions.toImmutableList())

  CardColumn(
    modifier = modifier.fillMaxWidth(),
    shape = Rectangle,
    contentPadding =
      PaddingValues(horizontal = LocalLedgerDimens.current.rowEnd, vertical = Dimens.Large),
  ) {
    AnimatedFlowRow(modifier = Modifier.fillMaxWidth()) {
      if (hasConditions || saved.filters.isNotEmpty()) {
        item(key = SAVED_KEY) {
          SavedFilterChip(saved, hasConditions, onClick = { showSaved = true })
        }
      }

      if (conditions.conditions.size > 1) {
        item(key = MATCH_KEY) {
          val isAny = conditions.op == Or
          Chip(
            text = if (isAny) Strings.commonMatchAny else Strings.commonMatchAll,
            colors = ChipDefaults.selectableColors(isSelected = true),
            onClick = { onAction(Action.SetConditionsOp(if (isAny) And else Or)) },
            role = Button,
          )
        }
      }

      conditions.conditions.fastForEachIndexed { index, condition ->
        item(key = conditionKeys[index]) {
          ConditionChip(
            condition = condition,
            names = names,
            onClick = { editing = index },
            onRemove = { onAction(Action.RemoveCondition(index)) },
          )
        }
      }

      item(key = ADD_KEY) {
        Chip(
          text = Strings.transactionsFilterAdd,
          colors = ChipDefaults.selectableColors(isSelected = false),
          trailingIcon = AktualIcons.Add,
          onClick = { adding = true },
          role = Button,
        )
      }
    }
    UnknownOperatorBanner(
      conditions.conditions.toImmutableList(),
      Modifier.padding(top = Dimens.Large),
    )
  }

  if (showSaved) {
    SavedFilterSheet(
      saved = saved,
      hasConditions = hasConditions,
      onAction = onAction,
      onName = { naming = it },
      onDismiss = { showSaved = false },
    )
  }

  naming?.let { mode ->
    FilterNameDialog(
      initialName = if (mode == Rename) saved.applied?.name.orEmpty() else "",
      onConfirm = { name ->
        naming = null
        onAction(if (mode == Rename) Action.RenameSavedFilter(name) else Action.SaveFilter(name))
      },
      onDismiss = { naming = null },
    )
  }

  if (entities == null) return

  if (adding) {
    AddFilterSheet(
      entities = entities,
      onAdd = { condition -> onAction(Action.AddCondition(condition)) },
      onDismiss = { adding = false },
    )
  }

  editing?.let { index ->
    conditions.conditions.getOrNull(index)?.let { condition ->
      ConditionSheet(
        condition = condition,
        data = entities,
        onChange = { changed -> onAction(Action.EditCondition(index, changed)) },
        onDelete = {
          editing = null
          onAction(Action.RemoveCondition(index))
        },
        onDismiss = { editing = null },
      )
    }
  }
}

// Picks a field, then edits the new condition on a page of the same sheet, with back returning
// to the fields. Only Done adds it, so the list isn't narrowed while it's still being edited
private const val SAVED_KEY = "saved"
private const val MATCH_KEY = "match"
private const val ADD_KEY = "add"

@Composable
private fun AddFilterSheet(
  entities: ConditionEntities,
  onAdd: (Condition) -> Unit,
  onDismiss: () -> Unit,
) {
  var draft by remember { mutableStateOf<Condition?>(null) }
  SheetHost(onDismiss = onDismiss) { host ->
    val condition = draft
    if (condition == null) {
      HostedSheet(onDismiss = host.dismiss) {
        FieldList(onSelect = { field -> draft = newCondition(field) })
      }
    } else {
      ConditionSheet(
        condition = condition,
        data = entities,
        onChange = { changed -> draft = changed },
        onDelete = {},
        onDismiss = { draft = null },
        // Read at Done, after a field still being typed in has committed
        onAdd = { draft?.let(onAdd) },
      )
    }
  }
}

@Composable
private fun ConditionChip(
  condition: Condition,
  names: ImmutableMap<String, String>,
  onClick: () -> Unit,
  onRemove: () -> Unit,
) {
  val label = condition.description(names)

  Chip(colors = ChipDefaults.selectableColors(isSelected = true), onClick = onClick) {
    Text(
      modifier = Modifier.weight(1f, fill = false),
      text = label,
      maxLines = 1,
      overflow = Ellipsis,
    )
    Icon(
      modifier =
        Modifier.size(ChipDefaults.IconSize)
          .requiredSize(RemoveTargetSize)
          .clip(CircleShape)
          .clickable(role = Button, onClick = onRemove)
          .padding((RemoveTargetSize - ChipDefaults.IconSize) / 2),
      imageVector = AktualIcons.Delete,
      contentDescription = Strings.transactionsFilterRemove(label),
    )
  }
}

@Composable
private fun FieldList(onSelect: (Field) -> Unit) =
  Column(modifier = Modifier.verticalScrollWithBar()) {
    Text(
      modifier = Modifier.padding(horizontal = Dimens.Huge).padding(bottom = Dimens.Large),
      text = Strings.transactionsFilterAdd,
      style = typography.headlineSmall,
    )
    val labelled = FILTER_FIELDS.fastMap { field ->
      field to field.label().capitalized()
    }
    val sorted = labelled.sortedBy { [_, label] -> label.lowercase() }
    sorted.fastForEach { [field, label] ->
      BottomSheetListItem(label = label, onClick = { onSelect(field) })
    }
  }

// Overflows the icon's space, so it doesn't make the chip taller than the others
private val RemoveTargetSize = 24.dp

@Preview
@Composable
private fun PreviewTransactionFilterChips(
  @PreviewParameter(FilterChipsProvider::class) params: ColorParams<ConditionSet>,
) =
  PreviewWithColorParams(params) {
    TransactionFilterChips(
      conditions = this,
      entities = PREVIEW_ENTITIES,
      saved = SavedFiltersState(),
      onAction = {},
    )
  }

private class FilterChipsProvider :
  ColorParamsProvider<ConditionSet>(
    "None" to ConditionSet(emptyList()),
    "One" to ConditionSet(listOf(Condition(Payee, Is, JsonPrimitive(PREVIEW_PAYEE)))),
    "Many" to
      ConditionSet(
        listOf(
          Condition(Payee, Is, JsonPrimitive(PREVIEW_PAYEE)),
          Condition(Notes, Contains, JsonPrimitive("a deliberately long note to check truncation")),
          Condition(Amount, GreaterThan, JsonPrimitive(PREVIEW_AMOUNT)),
        ),
        op = Or,
      ),
  )

private const val PREVIEW_PAYEE = "payee-1"
private const val PREVIEW_AMOUNT = -5000

private val PREVIEW_ENTITIES =
  ConditionEntityLists(
    accounts = persistentListOf(),
    categories = persistentListOf(),
    categoryGroups = persistentListOf(),
    payees = persistentListOf(ConditionEntity(PREVIEW_PAYEE, "Tesco")),
    names = persistentMapOf(PREVIEW_PAYEE to "Tesco"),
  )
