package aktual.budget.banksync.ui

import aktual.budget.banksync.domain.LastBankSync
import aktual.budget.banksync.domain.LastBankSync.DaysAgo
import aktual.budget.banksync.domain.LastBankSync.MinutesAgo
import aktual.budget.banksync.vm.BankSyncAccount
import aktual.budget.banksync.vm.BankSyncProvider
import aktual.budget.banksync.vm.Success
import aktual.budget.model.AccountId
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

internal object BankSyncPreview {
  val checking =
    BankSyncAccount(
      id = AccountId("checking"),
      name = "Checking",
      bankName = "Bankity Bank",
      lastSync = MinutesAgo(minutes = 5),
      status = Ok,
    )

  val savings =
    BankSyncAccount(
      id = AccountId("savings"),
      name = "Savings",
      bankName = "Bankity Bank",
      lastSync = DaysAgo(days = 3),
      status = ReauthRequired,
    )

  val creditCard =
    BankSyncAccount(
      id = AccountId("credit"),
      name = "Credit card with a very long name that doesn't fit",
      bankName = null,
      lastSync = Never,
      status = null,
    )

  val cash =
    BankSyncAccount(
      id = AccountId("cash"),
      name = "Cash",
      bankName = null,
      lastSync = Never,
      status = null,
    )

  val success =
    Success(
      providers =
        persistentListOf(
          BankSyncProvider(
            source = GoCardless,
            status = Configured,
            accounts = persistentListOf(checking, savings),
          ),
          BankSyncProvider(
            source = SimpleFin,
            status = NotConfigured,
            accounts =
              persistentListOf(
                creditCard,
                checking.copy(
                  id = AccountId("other"),
                  name = "Joint",
                  lastSync = LastBankSync.HoursAgo(hours = 1),
                  status = RateLimited,
                ),
              ),
          ),
        ),
      unlinked = persistentListOf(cash),
      canSync = true,
      canLink = true,
    )

  val syncing =
    success.copy(
      providers =
        success.providers
          .map { p ->
            p.copy(accounts = p.accounts.map { it.copy(isSyncing = true) }.toPersistentList())
          }
          .toPersistentList(),
      isSyncing = true,
    )

  val unlinkedOnly = Success(providers = persistentListOf(), unlinked = persistentListOf(cash))
}
