package aktual.budget.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.toImmutableList

@Immutable
data class TransactionSort(
  val field: Field,
  val direction: SortDirection = field.defaultDirection,
) {
  companion object {
    val Default = TransactionSort(Field.Default)
  }

  // defaultDirection is the way round a field sorts when it's first picked
  enum class Field(val defaultDirection: SortDirection) {
    Date(Descending),
    Account(Ascending),
    Payee(Ascending),
    Notes(Ascending),
    Category(Ascending),
    // Spending first
    Amount(Ascending),
    // Uncleared first
    Cleared(Ascending);

    companion object {
      val Default = Date
      val Entries = entries.toImmutableList()
    }
  }
}
