package aktual.budget.transactions.vm

import aktual.budget.model.AccountId
import aktual.budget.model.DbMetadataKey.Companion.TransactionDensity
import aktual.budget.model.SyncedPrefKey.PerAccount.HideReconciled
import aktual.budget.model.SyncedPrefKey.PerAccount.ShowExtraBalances
import aktual.budget.model.TransactionsDensity
import aktual.budget.transactions.domain.AccountViewPrefs
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.utils.mapState
import aktual.prefs.Preference
import aktual.prefs.TransactionPreferences
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

// How the list looks: the budget's density, the app's row options and each account's own options
@Inject
internal class TransactionsDisplay(
  private val prefs: BudgetLocalPreferences,
  private val transactionPreferences: TransactionPreferences,
  private val viewPrefs: AccountViewPrefs,
) {
  val density: StateFlow<TransactionsDensity> = prefs.mapState { meta ->
    meta[TransactionDensity] ?: Default
  }

  val alternateRowColours: Preference<Boolean>
    get() = transactionPreferences.alternateRowColours

  val expandSplits: Preference<Boolean>
    get() = transactionPreferences.expandSplits

  fun setDensity(density: TransactionsDensity) {
    prefs.update { meta -> meta.set(TransactionDensity, density) }
  }

  fun observeAccountOptions(account: AccountId): Flow<AccountViewOptions> =
    combine(
      viewPrefs.observeRunningBalance(account),
      viewPrefs.observe(HideReconciled(account)),
      viewPrefs.observe(ShowExtraBalances(account)),
      ::AccountViewOptions,
    )

  suspend fun setAccountOption(account: AccountId, option: AccountOption, enabled: Boolean) =
    when (option) {
      RunningBalance -> viewPrefs.setRunningBalance(account, enabled)
      HideReconciledRows -> viewPrefs.set(HideReconciled(account), enabled)
      ExtraBalances -> viewPrefs.set(ShowExtraBalances(account), enabled)
    }
}
