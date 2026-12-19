package aktual.budget.model

import androidx.compose.runtime.Immutable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.Serializable

@Immutable
value class TransactionsSpec(
  val accountSpec: AccountSpec = AllAccounts,
  val tagSpec: TagSpec = AllTags,
  val categorySpec: CategorySpec = AllCategories,
  // Overrides the other specs when set
  val filtered: FilteredSpec? = null,
) {
  // Every transaction of an account, a group or every account, not some of them
  val isAccountList: Boolean
    get() = tagSpec == AllTags && categorySpec == AllCategories && filtered == null

  // The search that narrows this list, if it's an account list and the search isn't empty. Tag,
  // category and filtered lists ignore it
  fun activeSearch(search: TransactionSearch): TransactionSearch? = search.takeIf {
    isAccountList && !it.isEmpty
  }
}

// A list narrowed to some transactions, under its own title
sealed interface FilteredSpec {
  val title: String

  // Drilled down to from a report
  value class Conditions(override val title: String, val filter: ConditionsFilter) : FilteredSpec

  value class LinkedToSchedule(override val title: String, val id: ScheduleId) : FilteredSpec

  // Opened from a bank sync's snackbar, to show what it added
  value class SpecificIds(override val title: String, val ids: List<TransactionId>) : FilteredSpec
}

sealed interface AccountSpec {
  value object AllAccounts : AccountSpec

  value class SpecificAccount(val id: AccountId) : AccountSpec

  value class Group(val group: AccountGroup) : AccountSpec
}

// The account lists of upstream's sidebar. Closed accounts are in neither budget group
@Serializable
enum class AccountGroup {
  OnBudget,
  OffBudget,
  Closed,
}

sealed interface TagSpec {
  value object AllTags : TagSpec

  value class SpecificTag(val id: TagId) : TagSpec
}

sealed interface CategorySpec {
  value object AllCategories : CategorySpec

  value object Uncategorised : CategorySpec

  // A null month covers every month
  value class SpecificCategory(val id: CategoryId, val month: YearMonth? = null) : CategorySpec {
    val dates: ClosedRange<LocalDate>
      get() = if (month == null) ALL_DATES else month.firstDay..month.lastDay
  }
}

private val ALL_DATES = LocalDate(1, 1, 1)..LocalDate(9999, 12, 31)
