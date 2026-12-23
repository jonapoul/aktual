package aktual.budget.rules.domain

import aktual.budget.model.Field
import aktual.budget.model.Operator
import kotlin.contracts.contract

// TYPE_INFO in packages/loot-core/src/shared/rules.ts
internal enum class FieldType(val ops: Set<Operator>) {
  Date(
    setOf(Is, IsApprox, IsBetween, GreaterThan, GreaterThanOrEquals, LessThan, LessThanOrEquals),
  ),
  Id(setOf(Is, Contains, Matches, OneOf, IsNot, DoesNotContain, NotOneOf, OnBudget, OffBudget)),
  Saved(emptySet()),
  String(
    setOf(
      Is,
      Contains,
      Matches,
      OneOf,
      IsNot,
      DoesNotContain,
      NotOneOf,
      HasTags,
      HasAnyTag,
      HasNoneOfTags,
    ),
  ),
  Number(
    setOf(Is, IsApprox, IsBetween, GreaterThan, GreaterThanOrEquals, LessThan, LessThanOrEquals),
  ),
  Boolean(setOf(Is)),
}

// FIELD_INFO in packages/loot-core/src/shared/rules.ts, keyed by the public field names
internal enum class RuleField(val type: FieldType, val disallowedOps: Set<Operator> = emptySet()) {
  ImportedPayee(FieldType.String, disallowedOps = setOf(HasTags, HasAnyTag, HasNoneOfTags)),
  Payee(Id, disallowedOps = setOf(OnBudget, OffBudget)),
  PayeeName(FieldType.String),
  Date(FieldType.Date),
  Notes(FieldType.String, disallowedOps = setOf(OneOf, NotOneOf)),
  Amount(FieldType.Number),
  Category(Id, disallowedOps = setOf(OnBudget, OffBudget)),
  CategoryGroup(Id, disallowedOps = setOf(OnBudget, OffBudget)),
  Account(Id),
  AccountGroup(Id, disallowedOps = setOf(OnBudget, OffBudget)),
  Cleared(FieldType.Boolean),
  Reconciled(FieldType.Boolean),
  Saved(FieldType.Saved),
  Transfer(FieldType.Boolean),
  Parent(FieldType.Boolean);

  // isValidOp in packages/loot-core/src/shared/rules.ts
  fun isValidOp(op: Operator): Boolean = op !in disallowedOps && op in type.ops
}

/**
 * The public field for a stored one. Rules are saved with the `transactions` table's column names
 * where they differ (acct, description, imported_description), see `fromInternalField` in
 * packages/loot-core/src/server/transactions/transaction-rules.ts. Null for fields rules can't use.
 */
internal fun Field.toRuleField(): RuleField? =
  when (this) {
    Acct,
    Account -> Account
    AccountGroup -> AccountGroup
    Amount -> Amount
    Category -> Category
    CategoryGroup -> CategoryGroup
    Date -> Date
    Description,
    Payee -> Payee
    Notes -> Notes
    PayeeName -> PayeeName
    ImportedDescription,
    ImportedPayee -> ImportedPayee
    Saved -> Saved
    Transfer -> Transfer
    Parent -> Parent
    Cleared -> Cleared
    Reconciled -> Reconciled
    Unknown -> null
  }

internal class RuleValidationException(message: String, cause: Throwable? = null) :
  IllegalArgumentException(message, cause)

internal inline fun ruleAssert(condition: Boolean, message: () -> String) {
  contract { returns() implies condition }
  if (!condition) throw RuleValidationException(message())
}
