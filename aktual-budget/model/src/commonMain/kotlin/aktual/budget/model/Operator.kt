package aktual.budget.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Immutable
@Serializable(OperatorSerializer::class)
sealed interface Operator {
  value object Contains :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  value object DoesNotContain :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  value object GreaterThan : AmountOperator, DateOperator

  value object GreaterThanOrEquals : AmountOperator, DateOperator

  value object HasAnyTag : NotesOperator, PayeeNameOperator

  value object HasTags : NotesOperator, PayeeNameOperator

  value object Is :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    AmountOperator,
    DateOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator,
    SavedOperator,
    ClearedOperator,
    ReconciledOperator,
    ParentOperator,
    TransferOperator

  value object IsApprox : AmountOperator, DateOperator

  value object IsBetween : AmountOperator, DateOperator

  value object IsNot :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  value object LessThan : AmountOperator, DateOperator

  value object LessThanOrEquals : AmountOperator, DateOperator

  value object Matches :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  value object NotOneOf :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  value object OffBudget : AccountOperator

  value object OnBudget : AccountOperator

  value object OneOf :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  fun string(): String = OperatorMap.first { it.second == this }.first

  companion object {
    fun parse(string: String): Operator = OperatorMap.single { it.first == string }.second
  }
}

sealed interface AccountOperator : Operator

sealed interface AccountGroupOperator : Operator

sealed interface AmountOperator : Operator

sealed interface CategoryGroupOperator : Operator

sealed interface CategoryOperator : Operator

sealed interface ClearedOperator : Operator

sealed interface DateOperator : Operator

sealed interface ImportedPayeeOperator : Operator

sealed interface NotesOperator : Operator

sealed interface ParentOperator : Operator

sealed interface PayeeOperator : Operator

sealed interface PayeeNameOperator : Operator

sealed interface ReconciledOperator : Operator

sealed interface SavedOperator : Operator

sealed interface TransferOperator : Operator

internal object OperatorSerializer : KSerializer<Operator> {
  override val descriptor = PrimitiveSerialDescriptor("Operator", STRING)

  override fun deserialize(decoder: Decoder): Operator = Operator.parse(decoder.decodeString())

  override fun serialize(encoder: Encoder, value: Operator) = encoder.encodeString(value.string())
}

private val OperatorMap: ImmutableSet<Pair<String, Operator>> by lazy {
  persistentSetOf(
    "contains" to Contains,
    "doesNotContain" to DoesNotContain,
    "gt" to GreaterThan,
    "gte" to GreaterThanOrEquals,
    "hasAnyTag" to HasAnyTag,
    "hasTags" to HasTags,
    "is" to Is,
    "isapprox" to IsApprox,
    "isbetween" to IsBetween,
    "isNot" to IsNot,
    "lt" to LessThan,
    "lte" to LessThanOrEquals,
    "matches" to Matches,
    "notOneOf" to NotOneOf,
    "offBudget" to OffBudget,
    "onBudget" to OnBudget,
    "oneOf" to OneOf,
  )
}
