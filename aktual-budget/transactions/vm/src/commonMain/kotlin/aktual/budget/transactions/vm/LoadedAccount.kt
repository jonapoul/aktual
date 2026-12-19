package aktual.budget.transactions.vm

import aktual.budget.db.Accounts
import aktual.budget.model.AccountGroup
import androidx.compose.runtime.Immutable
import kotlinx.datetime.YearMonth

@Immutable
sealed interface LoadedAccount {
  value object Loading : LoadedAccount

  value object AllAccounts : LoadedAccount

  value object Uncategorised : LoadedAccount

  @JvmInline value class SpecificAccount(val account: Accounts) : LoadedAccount

  @JvmInline value class Group(val group: AccountGroup) : LoadedAccount

  @JvmInline value class SpecificTag(val tag: String) : LoadedAccount

  // A list drilled down to from a report
  @JvmInline value class Filtered(val title: String) : LoadedAccount

  // A null month covers every month
  value class SpecificCategory(val name: String, val month: YearMonth?) : LoadedAccount
}
