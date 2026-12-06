package aktual.budget.transactions.vm

import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.TagsDao
import aktual.budget.model.AccountSpec
import aktual.budget.model.CategorySpec
import aktual.budget.model.TagSpec
import aktual.budget.model.TransactionsSpec
import aktual.budget.transactions.vm.LoadedAccount.AllAccounts
import aktual.budget.transactions.vm.LoadedAccount.SpecificAccount
import aktual.budget.transactions.vm.LoadedAccount.SpecificCategory
import aktual.budget.transactions.vm.LoadedAccount.SpecificTag
import aktual.budget.transactions.vm.LoadedAccount.Uncategorised
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Inject
internal class LoadedAccountLoader(
  private val accountDao: AccountDao,
  private val categoryDao: CategoryDao,
  private val tagsDao: TagsDao,
) {
  // A report's drilled down list has the title it was given. A tag-filtered screen titles itself
  // after the tag, then an uncategorised or category one after that filter; otherwise the title
  // follows the account.
  fun observe(spec: TransactionsSpec): Flow<LoadedAccount> {
    val tagSpec = spec.tagSpec
    val accountSpec = spec.accountSpec
    val categorySpec = spec.categorySpec
    val filtered = spec.filtered
    return when {
      filtered != null -> flowOf(LoadedAccount.Filtered(filtered.title))

      tagSpec is TagSpec.SpecificTag ->
        flow {
          val name = tagsDao.getTag(tagSpec.id)?.tag
          emit(if (name != null) SpecificTag(name) else AllAccounts)
        }

      categorySpec == CategorySpec.Uncategorised -> flowOf(Uncategorised)

      categorySpec is CategorySpec.SpecificCategory ->
        flow {
          val name = categoryDao.name(categorySpec.id)
          emit(if (name != null) SpecificCategory(name, categorySpec.month) else AllAccounts)
        }

      // Watched, so a rename from the edit sheet shows in the title
      accountSpec is AccountSpec.SpecificAccount ->
        accountDao.observe(accountSpec.id).map { account ->
          account ?: error("No account matching $accountSpec")
          SpecificAccount(account)
        }

      accountSpec is Group -> flowOf(LoadedAccount.Group(accountSpec.group))

      else -> flowOf(AllAccounts)
    }
  }

  fun observeChoices(): Flow<ImmutableList<AccountChoice>> =
    accountDao.observeAllActive().map { rows ->
      rows.map { AccountChoice(it.id, it.name) }.toImmutableList()
    }
}
