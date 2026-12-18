package aktual.budget.home.vm

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.BankSyncStatus
import aktual.budget.model.UpcomingLength
import aktual.budget.reports.vm.pinned.PinnedReport
import aktual.budget.reports.vm.pinned.ReportPage
import aktual.budget.schedules.domain.Schedule
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

@Immutable
value class HomeState(
  val budgetName: String?,
  val thisMonth: ThisMonthCardState = Loading,
  val attention: AttentionCardState = Loading,
  val upcoming: UpcomingCardState = Loading,
  val recent: RecentCardState = Loading,
  val accounts: AccountsCardState = Loading,
  val reports: ReportsCardState = Loading,
  // Every report that could be pinned, for picking one
  val reportChoices: ImmutableList<ReportPage> = persistentListOf(),
  val cards: ImmutableList<HomeCardType> = HomeCardType.entries.toImmutableList(),
) {
  // Nothing to show on any card, as in a brand new budget. A failed month still needs its card
  val isEmpty: Boolean
    get() =
      thisMonth != Failed &&
        attention == Empty &&
        upcoming == Empty &&
        recent == Empty &&
        accounts == Empty &&
        reports == Empty
}

@Immutable
sealed interface ThisMonthCardState {
  value object Loading : ThisMonthCardState

  value object Failed : ThisMonthCardState

  sealed interface Loaded : ThisMonthCardState {
    val month: YearMonth
    val daysLeft: Int

    // Positive when money has gone out
    val spent: Amount
    val budgeted: Amount
  }

  data class Envelope(
    override val month: YearMonth,
    override val daysLeft: Int,
    override val spent: Amount,
    override val budgeted: Amount,
    val toBudget: Amount,
  ) : Loaded

  value class Tracking(
    override val month: YearMonth,
    override val daysLeft: Int,
    override val spent: Amount,
    override val budgeted: Amount,
    val income: Amount,
    val incomeBudgeted: Amount,
  ) : Loaded {
    val remaining: Amount
      get() = budgeted - spent
  }
}

@Immutable
sealed interface AttentionCardState {
  value object Loading : AttentionCardState

  value object Empty : AttentionCardState

  value object Failed : AttentionCardState

  value class Loaded(val items: ImmutableList<AttentionItem>) : AttentionCardState
}

@Immutable
sealed interface AttentionItem {
  value class SyncFailed(val account: AccountId, val name: String, val status: BankSyncStatus) :
    AttentionItem

  // Stands in for the individual rows when too many accounts are failing
  value class SyncFailedMany(val count: Int) : AttentionItem

  value class Uncategorised(val count: Int) : AttentionItem

  value class Overspent(val categories: ImmutableList<OverspentCategory>) : AttentionItem

  value class OverdueSchedules(val count: Int) : AttentionItem
}

@Immutable
sealed interface UpcomingCardState {
  value object Loading : UpcomingCardState

  value object Empty : UpcomingCardState

  value object Failed : UpcomingCardState

  // total covers the hidden schedules too
  data class Loaded(
    val length: UpcomingLength,
    val today: LocalDate,
    val schedules: ImmutableList<Schedule>,
    val hiddenCount: Int,
    val total: Amount,
  ) : UpcomingCardState
}

@Immutable
sealed interface RecentCardState {
  value object Loading : RecentCardState

  value object Empty : RecentCardState

  value object Failed : RecentCardState

  value class Loaded(val transactions: ImmutableList<RecentTransaction>) : RecentCardState
}

@Immutable
sealed interface AccountsCardState {
  value object Loading : AccountsCardState

  value object Empty : AccountsCardState

  value object Failed : AccountsCardState

  // recent is the cut-down summary shown until the card is expanded, null if there's nothing to
  // hide
  value class Loaded(val summary: AccountsSummary, val recent: AccountsSummary? = null) :
    AccountsCardState
}

@Immutable
sealed interface ReportsCardState {
  value object Loading : ReportsCardState

  value object Empty : ReportsCardState

  value object Failed : ReportsCardState

  value class Loaded(val reports: ImmutableList<PinnedReport>, val canPinMore: Boolean) :
    ReportsCardState
}
