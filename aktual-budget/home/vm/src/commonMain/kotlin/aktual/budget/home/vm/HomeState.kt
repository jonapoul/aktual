package aktual.budget.home.vm

import aktual.budget.banksync.domain.LastBankSync
import aktual.budget.banksync.domain.LinkedTransactions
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
data class HomeState(
  val budgetName: String?,
  val thisMonth: ThisMonthCardState = Loading,
  val attention: AttentionCardState = Loading,
  val upcoming: UpcomingCardState = Loading,
  val recent: RecentCardState = Loading,
  val accounts: AccountsCardState = Loading,
  val reports: ReportsCardState = Loading,
  val bankSync: BankSyncCardState = Loading,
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
        reports == Empty &&
        bankSync == Empty
}

@Immutable
sealed interface ThisMonthCardState {
  data object Loading : ThisMonthCardState

  data object Failed : ThisMonthCardState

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

  data class Tracking(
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
  data object Loading : AttentionCardState

  data object Empty : AttentionCardState

  data object Failed : AttentionCardState

  data class Loaded(val items: ImmutableList<AttentionItem>) : AttentionCardState
}

@Immutable
sealed interface AttentionItem {
  data class SyncFailed(val account: AccountId, val name: String, val status: BankSyncStatus) :
    AttentionItem

  // Stands in for the individual rows when too many accounts are failing
  data class SyncFailedMany(val count: Int) : AttentionItem

  data class Uncategorised(val count: Int) : AttentionItem

  data class Overspent(val categories: ImmutableList<OverspentCategory>) : AttentionItem

  data class OverdueSchedules(val count: Int) : AttentionItem
}

@Immutable
sealed interface UpcomingCardState {
  data object Loading : UpcomingCardState

  data object Empty : UpcomingCardState

  data object Failed : UpcomingCardState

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
  data object Loading : RecentCardState

  data object Empty : RecentCardState

  data object Failed : RecentCardState

  data class Loaded(val transactions: ImmutableList<RecentTransaction>) : RecentCardState
}

@Immutable
sealed interface AccountsCardState {
  data object Loading : AccountsCardState

  data object Empty : AccountsCardState

  data object Failed : AccountsCardState

  // recent is the cut-down summary shown until the card is expanded, null if there's nothing to
  // hide
  data class Loaded(val summary: AccountsSummary, val recent: AccountsSummary? = null) :
    AccountsCardState
}

@Immutable
sealed interface ReportsCardState {
  data object Loading : ReportsCardState

  data object Empty : ReportsCardState

  data object Failed : ReportsCardState

  data class Loaded(val reports: ImmutableList<PinnedReport>, val canPinMore: Boolean) :
    ReportsCardState
}

@Immutable
sealed interface BankSyncCardState {
  data object Loading : BankSyncCardState

  // No open account is linked to a bank
  data object Empty : BankSyncCardState

  data object Failed : BankSyncCardState

  /**
   * [accounts] is cut down to the first few, [hiddenCount] covers the rest. [syncing] is null
   * unless a sync is running, and [result] is what the last one started here did. [canSync] is
   * false without a server to sync through.
   */
  data class Loaded(
    val accounts: ImmutableList<SyncedAccount>,
    val hiddenCount: Int,
    val summary: BankSyncHeadline,
    val syncing: SyncingProgress?,
    val result: SyncResult?,
    val canSync: Boolean,
  ) : BankSyncCardState
}

@Immutable data class SyncedAccount(val id: AccountId, val name: String, val status: SyncStatus)

@Immutable
sealed interface SyncStatus {
  // isStale when it's gone long enough without syncing to be worth a look
  data class Synced(val lastSync: LastBankSync) : SyncStatus {
    val isStale: Boolean
      get() = lastSync is DaysAgo && lastSync.days >= STALE_DAYS
  }

  data class Failed(val status: BankSyncStatus) : SyncStatus

  data object Syncing : SyncStatus

  data object Waiting : SyncStatus
}

// The line under the card's title, covering every linked account, hidden ones too
@Immutable
sealed interface BankSyncHeadline {
  data class Syncing(val progress: SyncingProgress) : BankSyncHeadline

  data class NeedsAttention(val count: Int) : BankSyncHeadline

  data class Stale(val count: Int) : BankSyncHeadline

  // The most recent sync of any account
  data class LastSynced(val lastSync: LastBankSync) : BankSyncHeadline
}

// How many of the accounts being synced are done
@Immutable data class SyncingProgress(val done: Int, val total: Int)

// linked is null when the sync added nothing that's still there
@Immutable data class SyncResult(val added: Int, val updated: Int, val linked: LinkedTransactions?)

const val STALE_DAYS = 3
