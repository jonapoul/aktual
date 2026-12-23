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
  data object Contains :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  data object DoesNotContain :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  data object GreaterThan : AmountOperator, DateOperator

  data object GreaterThanOrEquals : AmountOperator, DateOperator

  data object HasAnyTag : NotesOperator, PayeeNameOperator

  data object HasNoneOfTags : NotesOperator, PayeeNameOperator

  data object HasTags : NotesOperator, PayeeNameOperator

  data object Is :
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

  data object IsApprox : AmountOperator, DateOperator

  data object IsBetween : AmountOperator, DateOperator

  data object IsNot :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  data object LessThan : AmountOperator, DateOperator

  data object LessThanOrEquals : AmountOperator, DateOperator

  data object Matches :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    NotesOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  data object NotOneOf :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  data object OffBudget : AccountOperator

  data object OnBudget : AccountOperator

  data object OneOf :
    AccountOperator,
    AccountGroupOperator,
    CategoryOperator,
    CategoryGroupOperator,
    PayeeOperator,
    PayeeNameOperator,
    ImportedPayeeOperator

  /**
   * One this version doesn't know, e.g. added by a newer client. Keeps its [raw] name, so saving it
   * doesn't change it. It isn't valid for any field, and nothing can match it.
   */
  data class Unknown(val raw: String) : Operator

  fun string(): String = if (this is Unknown) raw else OperatorMap.first { it.second == this }.first

  companion object {
    fun parse(string: String): Operator =
      OperatorMap.firstOrNull { it.first == string }?.second ?: Unknown(string)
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
    "hasNoneOfTags" to HasNoneOfTags,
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
