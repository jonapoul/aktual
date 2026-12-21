package aktual.budget.banksync.vm

import aktual.budget.banksync.domain.lastBankSync
import aktual.budget.db.GetBankSyncAccounts
import aktual.budget.model.BankSyncStatus
import kotlin.time.Instant

internal fun GetBankSyncAccounts.toBankSyncAccount(now: Instant) =
  BankSyncAccount(
    id = id,
    name = name,
    bankName = bank_name,
    lastSync = lastBankSync(last_sync, now),
    status = bank_sync_status?.toAccountStatus(),
  )

// Upstream treats an account as linked if it has a sync source, and unlinking clears both
internal val GetBankSyncAccounts.isLinked: Boolean
  get() = account_sync_source != null && account_id != null

internal fun BankSyncStatus.toAccountStatus(): BankSyncAccountStatus =
  when (this) {
    Ok -> Ok
    Pending -> Pending
    SyncRequested -> SyncRequested
    Failed -> Failed
    ReauthRequired -> ReauthRequired
    AttentionRequired -> AttentionRequired
    RateLimitExceeded -> RateLimited
    TimedOut -> TimedOut
    AccountMissing -> AccountMissing
    else -> Unknown
  }
