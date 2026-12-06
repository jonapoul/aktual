package aktual.budget.transactions.vm.edit

import aktual.budget.budgeting.domain.BudgetMonthCalculator
import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.TagsDao
import aktual.budget.rules.domain.LoadedRules
import aktual.budget.rules.domain.TransactionRulesLoader
import aktual.budget.schedules.domain.Schedule
import aktual.budget.schedules.domain.SchedulesLoader
import aktual.budget.tags.domain.TagLabel
import aktual.budget.tags.domain.toTagLabels
import aktual.budget.transactions.domain.LastTransaction
import aktual.budget.transactions.domain.TransactionFields
import aktual.core.utils.Calendar
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.YearMonth

// What the editor starts from and offers to pick
@Inject
internal class EditorEntitiesLoader(
  private val accountDao: AccountDao,
  private val payeeDao: PayeeDao,
  private val categoryDao: CategoryDao,
  private val tagsDao: TagsDao,
  private val schedulesLoader: SchedulesLoader,
  private val budgetCalculator: BudgetMonthCalculator,
  private val rulesLoader: TransactionRulesLoader,
  private val lastTransaction: LastTransaction,
  private val calendar: Calendar,
) {
  suspend fun load(): EditorEntities =
    loadEditorEntities(payeeDao, categoryDao, accountDao, calendar.today())

  suspend fun loadRules(): LoadedRules = rulesLoader.load()

  // As upstream's TransactionEdit.tsx, a new transaction takes its date and account from the last
  // one added, unless the list it was added from has an account of its own
  fun newFields(target: EditTransactionTarget.New, entities: EditorEntities): TransactionFields {
    val last = lastTransaction.fields
    val account = target.account ?: last?.account
    return TransactionFields(
      account = account?.takeIf { id -> entities.options.accounts.any { it.id == id } },
      date = last?.date ?: calendar.today(),
      amount = Zero,
      payee = null,
      category = target.category?.takeIf { it in entities.categoryNames },
      notes = null,
      cleared = false,
      reconciled = false,
    )
  }

  fun observeTags(): Flow<ImmutableList<TagLabel>> =
    tagsDao.observeTags().map { rows -> rows.toTagLabels() }

  fun observeSchedules(): Flow<ImmutableList<Schedule>> = schedulesLoader.observe()

  fun observeBalances(month: YearMonth?): Flow<MonthBalances> =
    budgetCalculator.observeBalances(month).map { MonthBalances(month, it) }
}
