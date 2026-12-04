package aktual.budget.model

import alakazam.kotlin.SerializableByString
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.toImmutableList

@Immutable
data class PayeeLocationSort(val field: Field, val direction: SortDirection) {
  companion {
    val Default = PayeeLocationSort(Field.Default, SortDirection.Default)
  }

  enum class Field(override val value: String) : SerializableByString {
    PayeeName("payeeName"),
    DateSaved("dateSaved");

    companion {
      val Default = PayeeName
      val Entries = entries.toImmutableList()
    }
  }
}
