package aktual.budget.budgeting.domain

import aktual.budget.budgeting.domain.TemplateResult.Computed
import aktual.budget.budgeting.domain.TemplateResult.Failed
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Goal
import aktual.budget.model.Template
import aktual.budget.model.Template.Limit
import aktual.budget.model.Template.Period
import aktual.test.isEqualToList
import assertk.Assert
import assertk.all
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

// packages/loot-core/src/server/budget/{goal-template,category-template-context}.test.ts
@Suppress("TooManyFunctions")
internal class TemplateEngineTest {
  private val january = YearMonth(2024, 1)
  private val december = YearMonth(2023, 12)
  private val food = category("Food")
  private val rent = category("Rent")
  private val salary = category("Salary", isIncome = true, spent = 3_000.0)

  @Test
  fun `Lower priorities run out of funds last`() = runTest {
    val result =
      compute(
        data(toBudget = 150.0, food, rent),
        food to listOf(simple(100.0, priority = 2)),
        rent to listOf(simple(100.0, priority = 1)),
      )

    assertThat(result).budgets("Food" to 50.0, "Rent" to 100.0)
  }

  @Test
  fun `Goals are what the templates asked for`() = runTest {
    val result =
      compute(
        data(toBudget = 150.0, food),
        food to listOf(simple(100.0), simple(200.0, priority = 2), Template.Remainder(1.0)),
      )

    assertThat(result)
      .isComputed(TemplateBudget(food.id, Amount(150.0), Goal(Amount(300.0), isLongTerm = false)))
  }

  @Test
  fun `Priority 0 can go over the available funds`() = runTest {
    val result = compute(data(toBudget = 0.0, food), food to listOf(simple(100.0, priority = 0)))
    assertThat(result).budgets("Food" to 100.0)
  }

  @Test
  fun `Only fills in unbudgeted categories unless overwriting`() = runTest {
    val budgeted = food.copy(budgeted = Amount(50.0))
    val data = data(toBudget = 1_000.0, budgeted, rent)
    val templates = arrayOf(food to listOf(simple(100.0)), rent to listOf(simple(200.0)))

    assertThat(compute(data, *templates, overwrite = false)).budgets("Rent" to 200.0)
    assertThat(compute(data, *templates)).budgets("Food" to 100.0, "Rent" to 200.0)
  }

  @Test
  fun `Hidden categories only run when asked for`() = runTest {
    val hidden = food.copy(isHidden = true)
    val data = data(toBudget = 1_000.0, hidden, rent)
    val templates = arrayOf(food to listOf(simple(100.0)), rent to listOf(simple(200.0)))

    assertThat(compute(data, *templates)).budgets("Rent" to 200.0)
    assertThat(compute(data, *templates, only = setOf(food.id))).budgets("Food" to 100.0)
  }

  @Test
  fun `Income only takes templates in tracking budgets`() = runTest {
    val templates = salary to listOf(simple(100.0))
    assertThat(compute(data(toBudget = 0.0, salary), templates)).budgets()
    assertThat(compute(data(toBudget = 0.0, salary, type = Tracking), templates))
      .budgets("Salary" to 100.0)
  }

  @Test
  fun `Limits count what was left last month`() = runTest {
    val limited = listOf(Template.Simple(100.0, Limit(150.0, period = Monthly), priority = 1))

    assertThat(compute(data(1_000.0, food, lastBalance = 90.0), food to limited))
      .budgets("Food" to 60.0)
    assertThat(compute(data(1_000.0, food, lastBalance = 250.0), food to limited))
      .budgets("Food" to -100.0)
  }

  @Test
  fun `Held limits keep what's over them`() = runTest {
    val held = Limit(150.0, hold = true, period = Monthly)
    val result =
      compute(
        data(1_000.0, food, lastBalance = 250.0),
        food to listOf(Template.Simple(100.0, held, priority = 1)),
      )
    assertThat(result).budgets("Food" to 0.0)
  }

  @Test
  fun `Daily and weekly limits cover the month`() = runTest {
    val daily = Limit(1.0, period = Daily)
    val weekly = Limit(10.0, period = Weekly, start = LocalDate(2024, 1, 10))
    val result =
      compute(
        data(1_000.0, food, rent),
        food to listOf(Template.Simple(limit = daily, priority = 1)),
        rent to listOf(Template.Simple(limit = weekly, priority = 1)),
      )
    assertThat(result).budgets("Food" to 31.0, "Rent" to 40.0)
  }

  @Test
  fun `Remainders share what's left by weight`() = runTest {
    val result =
      compute(
        data(toBudget = 200.0, food, rent),
        food to listOf(Template.Remainder(3.0)),
        rent to listOf(Template.Remainder(1.0)),
      )
    assertThat(result).budgets("Food" to 150.0, "Rent" to 50.0)
  }

  @Test
  fun `Remainders over a limit go to the others`() = runTest {
    val result =
      compute(
        data(toBudget = 200.0, food, rent),
        food to listOf(Template.Remainder(1.0, Limit(20.0, period = Monthly))),
        rent to listOf(Template.Remainder(1.0)),
      )
    assertThat(result).budgets("Food" to 20.0, "Rent" to 180.0)
  }

  @Test
  fun `Remainders too small to share are left`() = runTest {
    val data = data(toBudget = 0.0, food)
    val sharing =
      List(size = 5) { CategoryTemplates(listOf(Template.Remainder(1.0)), food, data, carried = 0) }
    assertThat(sharing.fundRemainders(available = 2)).isEqualTo(2L)
  }

  @Test
  fun `Long-term goals keep what's budgeted`() = runTest {
    val budgeted = food.copy(budgeted = Amount(100.0))
    val result =
      compute(data(toBudget = 0.0, budgeted), food to listOf(Template.LongTermGoal(1_000.0)))
    assertThat(result)
      .isComputed(TemplateBudget(food.id, Amount(100.0), Goal(Amount(1_000.0), isLongTerm = true)))
  }

  @Test
  fun `Rounds to whole units when fractions are hidden`() = runTest {
    val data = data(toBudget = 1_000.0, food, hideFraction = true)
    assertThat(compute(data, food to listOf(simple(100.89)))).budgets("Food" to 101.0)
  }

  @Test
  fun `Repeats as often as it falls in the month`() = runTest {
    fun periodic(unit: Template.PeriodUnit, count: Int, start: LocalDate) =
      listOf(Template.Periodic(10.0, Period(unit, count), start, priority = 1))

    val data = data(toBudget = 1_000.0, food)
    val monday = LocalDate(2024, 1, 1)
    assertThat(compute(data, food to periodic(Week, 1, monday))).budgets("Food" to 50.0)
    assertThat(compute(data, food to periodic(Week, 2, LocalDate(2023, 12, 25))))
      .budgets("Food" to 20.0)
    assertThat(compute(data, food to periodic(Day, 10, monday))).budgets("Food" to 40.0)
    assertThat(compute(data, food to periodic(Month, 2, LocalDate(2023, 11, 30))))
      .budgets("Food" to 10.0)
    assertThat(compute(data, food to periodic(Year, 1, LocalDate(2023, 2, 1))))
      .budgets("Food" to 0.0)
    assertThat(compute(data, food to periodic(Month, 1, LocalDate(2024, 2, 1))))
      .budgets("Food" to 0.0)
  }

  @Test
  fun `Saves towards several targets at once`() = runTest {
    val targets =
      listOf(
        Template.By(1_000.0, YearMonth(2024, 3), priority = 1),
        Template.By(2_000.0, YearMonth(2024, 6), priority = 1),
      )
    assertThat(compute(data(5_000.0, food), food to targets)).budgets("Food" to 666.67)
    assertThat(compute(data(5_000.0, food, lastBalance = 5.0), food to targets))
      .budgets("Food" to 665.0)

    val repeating =
      listOf(
        Template.By(1_000.0, YearMonth(2023, 3), repeat = 12, priority = 1),
        Template.By(2_000.0, YearMonth(2023, 6), annual = true, priority = 1),
      )
    assertThat(compute(data(5_000.0, food), food to repeating)).budgets("Food" to 833.33)
  }

  @Test
  fun `Spending doesn't count against what's been saved`() = runTest {
    val spend = Template.Spend(1_000.0, YearMonth(2024, 3), from = december, priority = 1)
    val last = food.copy(spent = Amount(-40.0), balance = Amount(60.0))
    val data = data(5_000.0, food, last = last)
    assertThat(compute(data, food to listOf(spend))).budgets("Food" to 300.0)
  }

  @Test
  fun `Percentages of income`() = runTest {
    fun percent(category: String, previous: Boolean = false) =
      listOf(Template.Percentage(10.0, previous, category, priority = 1))

    val data = data(toBudget = 500.0, food, salary, income = 4_000.0)
    assertThat(compute(data, food to percent("all income"))).budgets("Food" to 400.0)
    assertThat(compute(data, food to percent("Available Funds"))).budgets("Food" to 50.0)
    assertThat(compute(data, food to percent("salary"))).budgets("Food" to 300.0)
    assertThat(compute(data, food to percent("all income", previous = true)))
      .budgets("Food" to 100.0)
  }

  @Test
  fun `Averages and copies`() = runTest {
    val data = data(toBudget = 5_000.0, food, last = food.copy(budgeted = Amount(70.0)))
    val average = Template.Average(3, adjustment = 10.0, adjustmentType = Percent, priority = 1)
    // January 2024 has five Mondays
    val weekly = Template.WeeklyAverage(numWeeks = 4, weekday = MONDAY, priority = 1)

    assertThat(compute(data, food to listOf(average))).budgets("Food" to 330.0)
    assertThat(compute(data, food to listOf(weekly))).budgets("Food" to 250.0)
    assertThat(compute(data, food to listOf(Template.Copy(1, priority = 1))))
      .budgets("Food" to 70.0)
  }

  @Test
  fun `Past targets are skipped with a warning`() = runTest {
    val target = Template.By(1_200.0, december, priority = 1)
    val stale = food.copy(budgeted = Amount(25.0), goal = Goal(Amount(1_200.0), isLongTerm = false))
    val templates = arrayOf(food to listOf(target), rent to listOf(simple(100.0)))

    assertThat(compute(data(1_000.0, stale, rent), *templates)).isInstanceOf<Computed>().all {
      prop(Computed::budgets).transform { it.map(TemplateBudget::category) }.isEqualToList(rent.id)
      prop(Computed::clearedGoals).isEqualToList(food.id)
      prop(Computed::expired).isEqualTo(mapOf(food.id to listOf(target)))
    }

    // Budgeting ahead, so the target hasn't passed yet
    assertThat(compute(data(1_000.0, stale, rent, currentMonth = december), *templates))
      .isInstanceOf<Computed>()
      .prop(Computed::expired)
      .transform { it.keys }
      .isEmpty()
  }

  @Test
  fun `Clears goals left without a template`() = runTest {
    val stale = food.copy(goal = Goal(Amount(10.0), isLongTerm = false))
    assertThat(compute(data(toBudget = 0.0, stale, rent)))
      .isInstanceOf<Computed>()
      .prop(Computed::clearedGoals)
      .isEqualToList(food.id)
  }

  @Test
  fun `Any error stops the whole run`() = runTest {
    val result =
      compute(
        data(1_000.0, food, rent),
        food to listOf(simple(100.0)),
        rent to listOf(Template.Invalid("#template x", "No")),
      )
    assertThat(result)
      .isEqualTo(Failed(mapOf(rent.id to TemplateError.Unreadable("#template x", "No"))))
  }

  @Test
  fun `Templates that can't be worked out`() = runTest {
    val limit = Limit(10.0, period = Monthly)
    val target = Template.By(10.0, YearMonth(2024, 5), priority = 1)
    val spend = Template.Spend(10.0, YearMonth(2024, 5), from = january, priority = 1)
    val goal = Template.LongTermGoal(10.0)
    val noInterval = Template.Periodic(10.0, Period(Day, 0), priority = 1)
    val noStart = Template.Simple(limit = Limit(10.0, period = Weekly), priority = 1)

    assertError(SchedulesUnsupported, Template.Schedule("Rent", priority = 1))
    assertError(InvalidInterval, noInterval)
    assertError(TemplateError.DifferentPriorities(lowest = 1), target, target.copy(priority = 2))
    assertError(
      TemplateError.UnknownIncomeCategory("Rent"),
      Template.Percentage(10.0, previous = false, category = "Rent", priority = 1),
    )
    assertError(
      MultipleLimits,
      Template.Simple(limit = limit, priority = 1),
      Template.Remainder(1.0, limit),
    )
    assertError(WeeklyLimitWithoutStart, noStart)
    assertError(MultipleSpends, spend, spend)
    assertError(MultipleGoals, goal, goal)
  }

  private suspend fun assertError(expected: TemplateError, vararg templates: Template) =
    assertThat(compute(data(1_000.0, food, rent), food to templates.toList()))
      .isEqualTo(Failed(mapOf(food.id to expected)))

  private fun Assert<TemplateResult>.isComputed(vararg budgets: TemplateBudget) =
    isInstanceOf<Computed>().prop(Computed::budgets).isEqualTo(budgets.toList())

  private fun Assert<TemplateResult>.budgets(vararg expected: Pair<String, Double>) =
    isInstanceOf<Computed>()
      .prop(Computed::budgets)
      .transform { budgets -> budgets.map { it.category to it.budgeted } }
      .isEqualTo(expected.map { [name, amount] -> CategoryId(name) to Amount(amount) })

  private suspend fun compute(
    data: TemplateData,
    vararg templates: Pair<CategoryMonth, List<Template>>,
    overwrite: Boolean = true,
    only: Set<CategoryId>? = null,
  ): TemplateResult =
    computeTemplates(data, templates.associate { it.first.id to it.second }, overwrite, only)

  private fun simple(amount: Double, priority: Int = 1) =
    Template.Simple(monthly = amount, priority = priority)

  private fun category(name: String, isIncome: Boolean = false, spent: Double = 0.0) =
    CategoryMonth(
      id = CategoryId(name),
      name = name,
      group = CategoryGroupId("group"),
      isIncome = isIncome,
      isHidden = false,
      budgeted = Zero,
      spent = Amount(spent),
      balance = Zero,
      carryover = false,
    )

  // The first category is the one with a previous month
  private fun data(
    toBudget: Double,
    vararg categories: CategoryMonth,
    type: BudgetType = Envelope,
    income: Double = 0.0,
    lastBalance: Double = 0.0,
    last: CategoryMonth = categories.first().copy(balance = Amount(lastBalance)),
    hideFraction: Boolean = false,
    currentMonth: YearMonth = january,
  ): TemplateData =
    FakeTemplateData(
      month =
        if (type == Envelope) {
          envelope(january, toBudget, income, *categories)
        } else {
          tracking(toBudget, *categories)
        },
      previous = envelope(december, toBudget = 0.0, income = 1_000.0, last),
      hideFraction = hideFraction,
      currentMonth = currentMonth,
    )

  private fun envelope(
    month: YearMonth,
    toBudget: Double,
    income: Double,
    vararg categories: CategoryMonth,
  ) =
    BudgetMonth.Envelope(
      month = month,
      toBudget = Amount(toBudget),
      budgeted = Zero,
      spent = Zero,
      balance = Zero,
      income = Amount(income),
      fromLastMonth = Zero,
      lastMonthOverspent = Zero,
      buffered = Zero,
      categories = categories.toList().toImmutableList(),
      groups = persistentListOf(),
    )

  private fun tracking(saved: Double, vararg categories: CategoryMonth) =
    BudgetMonth.Tracking(
      month = january,
      budgeted = Zero,
      spent = Zero,
      balance = Zero,
      income = Zero,
      incomeBudgeted = Amount(saved),
      categories = categories.toList().toImmutableList(),
    )

  private class FakeTemplateData(
    override val month: BudgetMonth,
    private val previous: BudgetMonth,
    override val hideFraction: Boolean,
    override val currentMonth: YearMonth,
  ) : TemplateData {
    override suspend fun month(month: YearMonth): BudgetMonth? =
      listOf(this.month, previous).firstOrNull { it.month == month }

    override suspend fun monthlyAverage(category: CategoryId, months: Int): Double = -30_000.0

    override suspend fun weeklyAverage(category: CategoryId, weeks: Int): Double = -5_000.0
  }
}
