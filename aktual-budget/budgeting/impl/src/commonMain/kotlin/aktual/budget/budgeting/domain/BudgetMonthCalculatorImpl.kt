package aktual.budget.budgeting.domain

import aktual.budget.db.BudgetCategories
import aktual.budget.db.BudgetCategoryGroups
import aktual.budget.db.BudgetSpentByMonth
import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.dao.CategoryBudget
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.SyncedPrefKey
import aktual.core.utils.Calendar
import aktual.core.utils.CoroutineContexts
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.datetime.YearMonth

@SingleIn(BudgetScope::class)
@ContributesBinding(BudgetScope::class)
class BudgetMonthCalculatorImpl(
  private val budgetDao: BudgetDao,
  private val preferencesDao: PreferencesDao,
  private val calendar: Calendar,
  private val contexts: CoroutineContexts,
) : BudgetMonthCalculator {
  private val latestEnd = MutableStateFlow<YearMonth?>(null)

  override fun observe(month: YearMonth): Flow<BudgetMonth> =
    observeRange(month..month).map { it.single() }.distinctUntilChanged()

  override fun observeRange(months: ClosedRange<YearMonth>): Flow<ImmutableList<BudgetMonth>> =
    combine(
        observeType(),
        budgetDao.observeEarliestTransactionDate(),
        observeShowGoals(),
      ) { type, earliest, showGoals ->
        Triple(type, budgetStart(earliest, calendar.today()), showGoals)
      }
      .distinctUntilChanged()
      .flatMapLatest { [type, start, showGoals] ->
        when (type) {
          Envelope -> observeEnvelope(start, months, showGoals)
          Tracking -> observeTracking(start, months, showGoals)
        }
      }
      .distinctUntilChanged()
      .flowOn(contexts.default)

  // The range only grows while the budget is open, so every month shown stays reachable. Clearing
  // allocations shrinks it the next time the budget opens
  override fun observeBounds(): Flow<ClosedRange<YearMonth>> =
    combine(observeType(), budgetDao.observeEarliestTransactionDate(), ::Pair)
      .distinctUntilChanged()
      .flatMapLatest { [type, earliest] ->
        budgetDao.observeLatestAllocation(type).map { latest ->
          budgetBounds(earliest, calendar.today(), latest)
        }
      }
      .map { bounds ->
        val end = bounds.endInclusive
        bounds.start..(latestEnd.updateAndGet { maxOf(it ?: end, end) } ?: end)
      }
      .distinctUntilChanged()
      .flowOn(contexts.default)

  // Upstream falls back to envelope budgeting too
  private fun observeType(): Flow<BudgetType> =
    preferencesDao
      .observe(SyncedPrefKey.Global.BudgetType)
      .map { BudgetType.from(it) ?: Envelope }
      .distinctUntilChanged()

  private fun observeShowGoals(): Flow<Boolean> =
    preferencesDao
      .observe(SyncedPrefKey.FeatureFlag.GoalTemplates)
      .map { it.toBoolean() }
      .distinctUntilChanged()

  private fun observeEnvelope(
    start: YearMonth,
    months: ClosedRange<YearMonth>,
    showGoals: Boolean,
  ): Flow<ImmutableList<BudgetMonth>> {
    val end = months.endInclusive
    return combine(
      budgetDao.observeCategoryGroups(),
      budgetDao.observeCategories(),
      budgetDao.observeSpentByMonth(start.firstDay, end.lastDay),
      budgetDao.observeEnvelopeBudgets(start, end),
      budgetDao.observeEnvelopeMonths(),
    ) { groups, categories, spent, budgets, budgetMonths ->
      val buffered = budgetMonths.mapNotNull { row ->
        row.id.value.toYearMonthOrNull()?.let { it to (row.buffered ?: Zero) }
      }
      budgetData(groups, categories, spent, budgets, showGoals, buffered.toMap())
        .envelopeMonths(start, months)
        .toImmutableList()
    }
  }

  private fun observeTracking(
    start: YearMonth,
    months: ClosedRange<YearMonth>,
    showGoals: Boolean,
  ): Flow<ImmutableList<BudgetMonth>> {
    val end = months.endInclusive
    return combine(
      budgetDao.observeCategoryGroups(),
      budgetDao.observeCategories(),
      budgetDao.observeSpentByMonth(start.firstDay, end.lastDay),
      budgetDao.observeTrackingBudgets(start, end),
    ) { groups, categories, spent, budgets ->
      budgetData(groups, categories, spent, budgets, showGoals)
        .trackingMonths(start, months)
        .toImmutableList()
    }
  }
}

private const val YEAR_MONTH_FACTOR = 100

private fun budgetData(
  groups: List<BudgetCategoryGroups>,
  categories: List<BudgetCategories>,
  spent: List<BudgetSpentByMonth>,
  budgets: List<CategoryBudget>,
  showGoals: Boolean,
  buffered: Map<YearMonth, Amount> = emptyMap(),
) =
  BudgetData(
    categories =
      categories.map { row ->
        BudgetCategory(
          id = row.id,
          name = row.name.orEmpty(),
          group = row.group_id,
          isIncome = row.is_income == true,
          isHidden = row.hidden,
          isGroupIncome = row.group_is_income == true,
          isGroupHidden = row.group_hidden,
        )
      },
    spent =
      spent.associate { row ->
        MonthCategory(row.month.toYearMonth(), row.category) to Amount(row.total)
      },
    budgets =
      budgets
        .map { if (showGoals) it else it.copy(goal = null) }
        .associateBy { MonthCategory(it.month, it.category) },
    buffered = buffered,
    groups =
      groups.map { row ->
        BudgetGroup(
          id = row.id,
          name = row.name.orEmpty(),
          isIncome = row.is_income == true,
          isHidden = row.hidden,
          sortOrder = row.sort_order,
        )
      },
  )

// Stored as YYYYMM
private fun Long.toYearMonth(): YearMonth =
  YearMonth(year = (this / YEAR_MONTH_FACTOR).toInt(), month = (this % YEAR_MONTH_FACTOR).toInt())

// Budget month IDs look like "2026-03"
private fun String.toYearMonthOrNull(): YearMonth? =
  try {
    YearMonth.parse(this)
  } catch (_: IllegalArgumentException) {
    null
  }
