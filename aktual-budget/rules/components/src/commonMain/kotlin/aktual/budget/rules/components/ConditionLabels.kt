package aktual.budget.rules.components

import aktual.budget.model.Amount
import aktual.budget.model.Condition
import aktual.budget.model.Field
import aktual.budget.model.Operator
import aktual.budget.rules.domain.AmountFlow
import aktual.budget.rules.domain.ConditionSchema
import aktual.budget.rules.domain.DAY_RANGE_END
import aktual.budget.rules.domain.DAY_RANGE_START
import aktual.budget.rules.domain.amountFlow
import aktual.budget.rules.domain.editableKind
import aktual.budget.rules.domain.toRecurConfigOrNull
import aktual.budget.schedules.components.description
import aktual.core.l10n.Strings
import aktual.core.ui.LocalDateFormatter
import aktual.core.ui.formattedString
import aktual.core.utils.capitalized
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

@Composable
fun Field.label(): String =
  when (this) {
    Account,
    Acct -> Strings.rulesFieldAccount
    AccountGroup -> Strings.rulesFieldAccountGroup
    Field.Amount -> Strings.rulesFieldAmount
    Category -> Strings.rulesFieldCategory
    CategoryGroup -> Strings.rulesFieldCategoryGroup
    Date -> Strings.rulesFieldDate
    Notes -> Strings.rulesFieldNotes
    Description,
    Payee -> Strings.rulesFieldPayee
    PayeeName -> Strings.rulesFieldPayeeName
    ImportedDescription,
    ImportedPayee -> Strings.rulesFieldImportedPayee
    Saved -> Strings.rulesFieldSaved
    Transfer -> Strings.rulesFieldTransfer
    Parent -> Strings.rulesFieldParent
    Cleared -> Strings.rulesFieldCleared
    Reconciled -> Strings.rulesFieldReconciled
    Unknown -> Strings.rulesFieldUnknown
  }

// The field with its direction, e.g. "amount (outflow)"
@Composable
fun Condition.fieldLabel(): String =
  when (amountFlow) {
    Either -> field.label()
    Inflow -> Strings.rulesFieldAmountInflow
    Outflow -> Strings.rulesFieldAmountOutflow
  }

@Composable
fun AmountFlow.label(): String =
  when (this) {
    Either -> Strings.reportsFormulaQueryFlowEither
    Inflow -> Strings.reportsFormulaQueryFlowInflow
    Outflow -> Strings.reportsFormulaQueryFlowOutflow
  }

@Composable
fun Operator.label(): String =
  when (this) {
    Contains -> Strings.rulesOperatorContains
    DoesNotContain -> Strings.rulesOperatorDoesNotContain
    GreaterThan -> Strings.rulesOperatorGreaterThan
    GreaterThanOrEquals -> Strings.rulesOperatorGreaterThanOrEquals
    HasAnyTag -> Strings.rulesOperatorHasAnyTag
    HasNoneOfTags -> Strings.rulesOperatorHasNoneOfTags
    HasTags -> Strings.rulesOperatorHasTags
    Is -> Strings.rulesOperatorIs
    IsApprox -> Strings.rulesOperatorIsApprox
    IsBetween -> Strings.rulesOperatorIsBetween
    IsNot -> Strings.rulesOperatorIsNot
    LessThan -> Strings.rulesOperatorLessThan
    LessThanOrEquals -> Strings.rulesOperatorLessThanOrEquals
    Matches -> Strings.rulesOperatorMatches
    NotOneOf -> Strings.rulesOperatorNotOneOf
    OffBudget -> Strings.rulesOperatorOffBudget
    OnBudget -> Strings.rulesOperatorOnBudget
    OneOf -> Strings.rulesOperatorOneOf
    is Unknown -> Strings.rulesOperatorUnknown(raw)
  }

@Composable
fun Condition.valueLabel(
  names: ImmutableMap<String, String>,
  schema: ConditionSchema = FilterConditions,
): String? =
  when (editableKind(schema)) {
    Entity ->
      value.jsonPrimitive.contentOrNull?.let { names.nameOf(it) }
        ?: Strings.reportsFormulaQueryNothing
    EntityList -> (value as JsonArray).map { names.nameOf(it.jsonPrimitive.content) }.joinToString()
    TextList -> (value as JsonArray).joinToString { it.jsonPrimitive.content }
    Text,
    Day -> value.jsonPrimitive.content
    DayRange ->
      value.jsonObject.let { range ->
        Strings.reportsFormulaQueryDayRange(
          range[DAY_RANGE_START]?.jsonPrimitive?.content.orEmpty(),
          range[DAY_RANGE_END]?.jsonPrimitive?.content.orEmpty(),
        )
      }
    Recurrence -> value.toRecurConfigOrNull()?.description(LocalDateFormatter.current)
    Money -> Amount(value.jsonPrimitive.long).formattedString()
    Flag ->
      if (value.jsonPrimitive.boolean) {
        Strings.reportsFormulaQueryTrue
      } else {
        Strings.reportsFormulaQueryFalse
      }
    NoValue -> null
    null -> value.toString()
  }

// E.g. "Category is one of Food, Fuel"
@Composable
fun Condition.description(
  names: ImmutableMap<String, String>,
  schema: ConditionSchema = FilterConditions,
): String =
  listOfNotNull(
      fieldLabel().capitalized(),
      operator.label(),
      valueLabel(names, schema),
    )
    .joinToString(separator = " ")
