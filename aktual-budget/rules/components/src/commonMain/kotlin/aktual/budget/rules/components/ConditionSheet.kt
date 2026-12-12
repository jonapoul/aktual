package aktual.budget.rules.components

import aktual.budget.model.Condition
import aktual.budget.model.Field
import aktual.budget.rules.domain.AmountFlow
import aktual.budget.rules.domain.ConditionEntities
import aktual.budget.rules.domain.ConditionSchema
import aktual.budget.rules.domain.amountFlow
import aktual.budget.rules.domain.editableKind
import aktual.budget.rules.domain.entities
import aktual.budget.rules.domain.newCondition
import aktual.budget.rules.domain.operators
import aktual.budget.rules.domain.withAmountFlow
import aktual.budget.rules.domain.withOperator
import aktual.core.l10n.Strings
import aktual.core.ui.AktualExposedDropDownMenu
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.SectionLabel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.ImmutableList

/**
 * Edits one condition of a query. Conditions the editor can't show can only be deleted. Done closes
 * the sheet before calling [onDone], so a sheet editing a draft can save it then.
 *
 * With [onAdd] set, the condition is a new one that isn't saved yet: there's no delete, and Done
 * closes the whole sheet before calling [onAdd]. Without [onDelete] it can't be deleted either.
 */
@Composable
fun ConditionSheet(
  condition: Condition,
  data: ConditionEntities,
  onChange: (Condition) -> Unit,
  onDelete: (() -> Unit)?,
  onDismiss: () -> Unit,
  schema: ConditionSchema = FilterConditions,
  fields: ImmutableList<Field> = schema.fields,
  onDone: () -> Unit = {},
  confirm: QuerySheetConfirm = Done,
  onAdd: (() -> Unit)? = null,
) =
  HostedSheet(onDismiss = onDismiss) {
    var pickingEntity by rememberSaveable { mutableStateOf(false) }
    val kind = condition.editableKind(schema)
    if (pickingEntity && (kind == Entity || kind == EntityList)) {
      EntitySheet(
        kind = kind,
        value = condition.value,
        entities = data.entities(condition.field),
        onChange = { value -> onChange(condition.copy(value = value)) },
        onDismiss = { pickingEntity = false },
      )
    } else {
      QuerySheetPage(
        title =
          if (onAdd == null) {
            Strings.reportsFormulaQueryEditCondition
          } else {
            Strings.reportsFormulaQueryAddCondition
          },
        close = if (onAdd == null) ::close else ::dismiss,
        onDelete = onDelete?.takeIf { onAdd == null },
        onDone = onAdd ?: onDone,
        confirm = if (onAdd == null) confirm else Add,
      ) {
        ConditionContent(
          condition = condition,
          schema = schema,
          fields = fields,
          data = data,
          onChange = onChange,
          onPickEntity = { pickingEntity = true },
        )
      }
    }
  }

@Composable
private fun ColumnScope.ConditionContent(
  condition: Condition,
  schema: ConditionSchema,
  fields: ImmutableList<Field>,
  data: ConditionEntities,
  onChange: (Condition) -> Unit,
  onPickEntity: () -> Unit,
) {
  val kind = condition.editableKind(schema)
  if (kind == null) {
    val summary = "${condition.fieldLabel()} ${condition.operator.label()} ${condition.value}"
    Text(
      text = Strings.reportsFormulaQueryUnsupportedCondition(summary),
      style = typography.bodyMedium,
      color = colors.textTertiary,
    )
  } else {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
      Column(modifier = Modifier.weight(1f)) {
        SectionLabel(Strings.reportsFormulaQueryField)
        AktualExposedDropDownMenu(
          modifier = Modifier.fillMaxWidth(),
          value = condition.field,
          onValueChange = { field -> onChange(newCondition(field, schema)) },
          options = fields,
          string = { field -> field.label() },
          textStyle = typography.bodyMedium,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        SectionLabel(Strings.reportsFormulaQueryOperator)
        AktualExposedDropDownMenu(
          modifier = Modifier.fillMaxWidth(),
          value = condition.operator,
          onValueChange = { op -> onChange(condition.withOperator(op, schema, data.names)) },
          options = condition.operators(schema),
          string = { op -> op.label() },
          textStyle = typography.bodyMedium,
        )
      }
    }

    val flow = condition.amountFlow
    if (condition.field == Amount) {
      Column {
        SectionLabel(Strings.reportsFormulaQueryFlow)
        AktualSlidingToggleButton(
          modifier = Modifier.fillMaxWidth(),
          selected = flow,
          options = AmountFlow.all,
          onSelect = { onChange(condition.withAmountFlow(it)) },
          string = { it.label() },
        )
      }
    }

    ConditionValue(
      kind = kind,
      value = condition.value,
      names = data.names,
      onChange = { value -> onChange(condition.copy(value = value)) },
      onPickEntity = onPickEntity,
      isSigned = flow == Either,
    )
  }
}
