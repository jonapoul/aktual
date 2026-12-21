package aktual.budget.home.vm

import aktual.budget.banksync.domain.BankSyncController
import aktual.budget.banksync.domain.BankSyncProgress
import aktual.budget.banksync.domain.BankSyncSummary
import aktual.budget.banksync.domain.LastBankSync
import aktual.budget.banksync.domain.canBankSync
import aktual.budget.banksync.domain.lastBankSync
import aktual.budget.banksync.domain.status
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.AccountId
import aktual.budget.model.BudgetId
import aktual.core.model.BudgetServer
import aktual.log
import dev.zacsweers.metro.Inject
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal data class BankSyncOverview(
  val accounts: ImmutableList<SyncedAccount>,
  val progress: SyncingProgress?,
)

// What the home screen's bank sync card shows, and starting a sync from it. Syncs run in the
// controller, so they carry on after the screen closes
@Inject
internal class HomeBankSync(
  private val accountsSummaryLoader: AccountsSummaryLoader,
  private val controller: BankSyncController,
  private val ticker: MinuteTicker,
  private val transactionDao: TransactionDao,
  server: BudgetServer,
  budgetId: BudgetId,
) {
  // The demo budget fakes the bank, so it can sync without a server even though it can't link
  val canSync: Boolean = server.canBankSync(budgetId)

  // One account, unless a sync is already running
  fun start(account: AccountId) {
    if (!controller.start(setOf(account))) log.d { "Bank sync already running" }
  }

  // What each finished sync did, wherever it was started
  fun results(): Flow<SyncResult?> =
    controller.finished.map { results ->
      BankSyncSummary.of(results, transactionDao::sortIds)?.toSyncResult()
    }

  fun observe(): Flow<BankSyncOverview> =
    combine(accountsSummaryLoader.observe(), controller.progress, ticker.observe()) {
        summary,
        progress,
        now ->
        BankSyncOverview(
          accounts = summary.syncedAccounts(now, progress),
          progress = progress.toSyncingProgress(),
        )
      }
      .distinctUntilChanged()
}

// Open linked accounts in sidebar order, as the sync last left them or as the running one has them.
// Closed accounts don't sync
internal fun AccountsSummary.syncedAccounts(
  now: Instant,
  progress: BankSyncProgress,
): ImmutableList<SyncedAccount> =
  (onBudget.accounts + offBudget.accounts)
    .mapNotNull { account ->
      val stored =
        when (val state = account.syncState) {
          NotLinked -> return@mapNotNull null
          is Failed -> SyncStatus.Failed(state.status)
          is Ok -> SyncStatus.Synced(lastBankSync(state.lastSync, now))
        }
      SyncedAccount(account.id, account.name, progress.statusOf(account.id) ?: stored)
    }
    .toImmutableList()

// The controller syncs one account at a time, the first still pending
private fun BankSyncProgress.statusOf(account: AccountId): SyncStatus? {
  if (!isRunning) return null
  val result = results.lastOrNull { it.account == account }
  return when {
    result is Synced -> SyncStatus.Synced(JustNow)
    result is Failed -> SyncStatus.Failed(result.error.status)
    pending.firstOrNull() == account -> Syncing
    account in pending -> Waiting
    else -> null
  }
}

private fun BankSyncProgress.toSyncingProgress(): SyncingProgress? =
  if (isRunning) SyncingProgress(done = results.size, total = results.size + pending.size) else null

// In priority order
internal fun BankSyncOverview.headline(): BankSyncHeadline {
  val statuses = accounts.map { it.status }
  val failed = statuses.count { it is Failed }
  val stale = statuses.count { it is Synced && it.isStale }
  return when {
    progress != null -> BankSyncHeadline.Syncing(progress)
    failed > 0 -> BankSyncHeadline.NeedsAttention(failed)
    stale > 0 -> BankSyncHeadline.Stale(stale)
    else ->
      BankSyncHeadline.LastSynced(
        statuses.filterIsInstance<SyncStatus.Synced>().map { it.lastSync }.minByOrNull { it.age() }
          ?: Never,
      )
  }
}

// Minutes since the sync, for finding the latest
private fun LastBankSync.age(): Long =
  when (this) {
    JustNow -> 0L
    is MinutesAgo -> minutes.toLong()
    is HoursAgo -> hours * 60L
    is DaysAgo -> days * 60L * 24L
    Never -> MAX_VALUE
  }

// Only accounts that synced count. Failures show on their rows
internal fun BankSyncSummary.toSyncResult(): SyncResult? =
  when (this) {
    is Synced -> SyncResult(added, updated, linked)
    is Failed -> null
    is Several -> if (synced == 0) null else SyncResult(added, updated, linked)
  }
