package aktual.budget.home.vm

import aktual.budget.banksync.domain.BankSyncError
import aktual.budget.banksync.domain.BankSyncProgress
import aktual.budget.banksync.domain.BankSyncResult
import aktual.budget.banksync.domain.BankSyncSummary
import aktual.budget.banksync.domain.LastBankSync
import aktual.budget.db.GetAllWithBalances
import aktual.budget.model.AccountId
import aktual.budget.model.AccountSyncSource
import aktual.budget.model.BankSyncStatus
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.toImmutableList

class HomeBankSyncTest {
  @Test
  fun `Unlinked and closed accounts are left out`() {
    val summary =
      listOf(
          row("a"),
          row("b", linked = false),
          row("c", closed = true),
          row("d", offBudget = true),
        )
        .toAccountsSummary()

    assertThat(summary.syncedAccounts(NOW, BankSyncProgress()).map { it.id.value })
      .containsExactly("a", "d")
  }

  @Test
  fun `Stored state shows when nothing is running`() {
    val summary =
      listOf(row("a", lastSync = 5.minutes), row("b", status = ReauthRequired)).toAccountsSummary()

    assertThat(summary.syncedAccounts(NOW, BankSyncProgress()).map { it.status })
      .containsExactly(
        SyncStatus.Synced(LastBankSync.MinutesAgo(5)),
        SyncStatus.Failed(ReauthRequired),
      )
  }

  @Test
  fun `A running sync's failures show on their rows`() {
    val summary = listOf(row("a", lastSync = 5.minutes)).toAccountsSummary()
    val progress =
      BankSyncProgress(
        isRunning = true,
        results = listOf(BankSyncResult.Failed(AccountId("a"), "a", BankSyncError.Internal(null))),
      )

    assertThat(summary.syncedAccounts(NOW, progress).map { it.status })
      .containsExactly(SyncStatus.Failed(Failed))
  }

  @Test
  fun `Accounts unsynced for days are stale`() {
    assertThat(SyncStatus.Synced(LastBankSync.DaysAgo(STALE_DAYS)).isStale).isEqualTo(true)
    assertThat(SyncStatus.Synced(LastBankSync.DaysAgo(STALE_DAYS - 1)).isStale).isEqualTo(false)
    assertThat(SyncStatus.Synced(Never).isStale).isEqualTo(false)
  }

  @Test
  fun `Headline puts failures before staleness before the latest sync`() {
    val failed = SyncStatus.Failed(Failed)
    val stale = SyncStatus.Synced(LastBankSync.DaysAgo(5))
    val recent = SyncStatus.Synced(LastBankSync.MinutesAgo(5))
    val older = SyncStatus.Synced(LastBankSync.HoursAgo(2))

    assertThat(overview(failed, stale, recent).headline())
      .isEqualTo(BankSyncHeadline.NeedsAttention(1))
    assertThat(overview(stale, stale, recent).headline()).isEqualTo(BankSyncHeadline.Stale(2))
    assertThat(overview(older, recent).headline())
      .isEqualTo(BankSyncHeadline.LastSynced(LastBankSync.MinutesAgo(5)))
    assertThat(overview(SyncStatus.Synced(Never)).headline())
      .isEqualTo(BankSyncHeadline.LastSynced(Never))
  }

  @Test
  fun `Headline shows a running sync first`() {
    val progress = SyncingProgress(done = 1, total = 2)
    val overview =
      BankSyncOverview(
        listOf(account(SyncStatus.Failed(Failed))).toImmutableList(),
        progress,
      )

    assertThat(overview.headline()).isEqualTo(BankSyncHeadline.Syncing(progress))
  }

  @Test
  fun `Only syncs that synced something have a result`() {
    assertThat(BankSyncSummary.Synced("a", added = 1, updated = 2).toSyncResult())
      .isEqualTo(SyncResult(added = 1, updated = 2, linked = null))
    assertThat(BankSyncSummary.Failed("a").toSyncResult()).isNull()
    assertThat(
        BankSyncSummary.Several(synced = 0, failed = 2, added = 0, updated = 0).toSyncResult(),
      )
      .isNull()
    assertThat(
        BankSyncSummary.Several(synced = 1, failed = 1, added = 3, updated = 0).toSyncResult(),
      )
      .isEqualTo(SyncResult(added = 3, updated = 0, linked = null))
  }

  private fun overview(vararg statuses: SyncStatus) =
    BankSyncOverview(statuses.map(::account).toImmutableList(), progress = null)

  private fun account(status: SyncStatus) = SyncedAccount(AccountId("a"), "a", status)

  private fun row(
    id: String,
    linked: Boolean = true,
    closed: Boolean = false,
    offBudget: Boolean = false,
    status: BankSyncStatus? = null,
    lastSync: Duration? = null,
  ) =
    GetAllWithBalances(
      id = AccountId(id),
      name = id,
      offbudget = offBudget,
      closed = closed,
      account_sync_source = if (linked) AccountSyncSource.SimpleFin else null,
      account_id = if (linked) "remote-$id" else null,
      bank_sync_status = status,
      last_sync = lastSync?.let { NOW - it },
      balance = 0,
      last_activity = null,
      account_group_id = null,
    )
}
