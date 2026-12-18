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
import assertk.assertions.isGreaterThan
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
  private val november = YearMonth(2023, 11)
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
  fun `Weekly limits only count weeks starting in the month`() = runTest {
    fun limited(start: LocalDate, amount: Double) =
      listOf(Template.Simple(1_000.0, Limit(amount, period = Weekly, start = start), priority = 1))

    val data = data(1_000.0, food, rent)
    val result =
      compute(
        data,
        food to limited(LocalDate(2024, 1, 15), amount = 50.0),
        rent to limited(LocalDate(2023, 12, 25), amount = 100.0),
      )
    assertThat(result).budgets("Food" to 150.0, "Rent" to 500.0)
  }

  @Test
  fun `Daily limits use the days in the month`() {
    val daily = Limit(10.0, period = Daily)
    assertThat(daily.centsIn(YearMonth(2023, 2))).isEqualTo(28_000L)
    assertThat(daily.centsIn(YearMonth(2024, 2))).isEqualTo(29_000L)
  }

  @Test
  fun `Releases what's over a weekly limit unless held`() {
    fun excess(hold: Boolean): Long {
      val cap = Template.Cap(50.0, hold, Weekly, LocalDate(2024, 1, 1))
      return CategoryTemplates(listOf(cap), food, data(0.0, food), carried = 30_000).limitExcess
    }

    assertThat(excess(hold = false)).isEqualTo(5_000L)
    assertThat(excess(hold = true)).isEqualTo(0L)
  }

  @Test
  fun `Refills up to the limit`() = runTest {
    fun refill(cap: Template.Cap) = listOf(Template.Refill(priority = 1), cap)

    val monthly = Template.Cap(150.0, period = Monthly)
    val weekly = Template.Cap(100.0, period = Weekly, start = LocalDate(2024, 1, 1))
    val daily = Template.Cap(10.0, period = Daily)

    assertThat(compute(data(1_000.0, food, lastBalance = 90.0), food to refill(monthly)))
      .budgets("Food" to 60.0)
    assertThat(compute(data(1_000.0, food), food to refill(weekly))).budgets("Food" to 500.0)
    assertThat(compute(data(1_000.0, food), food to refill(daily))).budgets("Food" to 310.0)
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
  fun `Remainders take the last cent but never more than is left`() {
    val templates = CategoryTemplates(listOf(Template.Remainder(1.0)), food, data(0.0, food), 0)
    assertThat(templates.fundRemainder(available = 101, perWeight = 100.0)).isEqualTo(101L)
    assertThat(templates.fundRemainder(available = 99, perWeight = 100.0)).isEqualTo(99L)
  }

  @Test
  fun `Remainders stop at the limit and drop hidden fractions`() {
    val limited = listOf(Template.Remainder(1.0), Template.Cap(100.0, period = Monthly))
    val capped = CategoryTemplates(limited, food, data(0.0, food), carried = 3_000)
    assertThat(capped.fundRemainder(available = 10_000, perWeight = 8_000.0)).isEqualTo(7_000L)

    val hidden = data(0.0, food, hideFraction = true)
    val whole = CategoryTemplates(listOf(Template.Remainder(1.0)), food, hidden, carried = 0)
    assertThat(whole.fundRemainder(available = 20_000, perWeight = 12_345.0)).isEqualTo(12_300L)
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
  fun `Spending targets count what's been budgeted since the first month`() = runTest {
    val spend = Template.Spend(1_000.0, january, from = november, priority = 1)

    fun data(novemberBalance: Double) =
      data(
        5_000.0,
        food,
        last = food.copy(budgeted = Amount(100.0)),
        before =
          listOf(
            envelope(
              november,
              toBudget = 0.0,
              income = 0.0,
              food.copy(spent = Amount(-100.0), balance = Amount(novemberBalance)),
            ),
          ),
      )

    assertThat(compute(data(200.0), food to listOf(spend))).budgets("Food" to 600.0)
    assertThat(compute(data(1_200.0), food to listOf(spend))).budgets("Food" to 0.0)
  }

  @Test
  fun `Repeating spending targets save for the next one`() = runTest {
    val spend = Template.Spend(1_000.0, december, from = november, repeat = 3, priority = 1)
    assertThat(compute(data(5_000.0, food), food to listOf(spend))).budgets("Food" to 333.33)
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
  fun `Past targets don't hold back the others`() = runTest {
    val past = Template.By(1_200.0, december, priority = 1)
    val next = Template.By(600.0, YearMonth(2024, 2), priority = 1)

    assertThat(compute(data(1_000.0, food), food to listOf(past, next))).budgets("Food" to 300.0)
    // What's left from the past target stays in the category
    assertThat(compute(data(1_000.0, food, lastBalance = 1_000.0), food to listOf(past, next)))
      .budgets("Food" to 0.0)
    assertError(TemplateError.DifferentPriorities(lowest = 1), past.copy(priority = 2), next)
  }

  @Test
  fun `A goal keeps a category with past targets`() = runTest {
    val past = Template.By(1_200.0, december, priority = 1)
    val result = compute(data(1_000.0, food), food to listOf(past, Template.LongTermGoal(500.0)))
    assertThat(result)
      .isComputed(TemplateBudget(food.id, Zero, Goal(Amount(500.0), isLongTerm = true)))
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

    assertError(TemplateError.UnknownSchedule("Rent"), Template.Schedule("Rent", priority = 1))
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

  // packages/loot-core/src/server/budget/category-template-context.test.ts schedule templates
  @Test
  fun `Schedules budget what they forecast`() = runTest {
    val [templates, schedules] = twoSchedules()

    val result = compute(data(1_000.0, food, schedules = schedules), food to templates)

    val expected = forecastSchedules(templates, january, 0, food, isTracking = false, schedules)
    assertThat(expected).isGreaterThan(0)
    assertThat(result).budgets("Food" to expected / 100.0)
  }

  @Test
  fun `Schedules budget nothing when last month left more than they need`() = runTest {
    val [templates, schedules] = twoSchedules()
    val data = data(1_000.0, food, lastBalance = 5_000.0, schedules = schedules)

    assertThat(compute(data, food to templates)).budgets("Food" to 0.0)
  }

  @Test
  fun `Schedules and targets need the same priority`() = runTest {
    val schedules =
      FakeScheduleData(schedules = mutableListOf(testSchedule("Rent", "2024-03-01", -1, Monthly)))
    val templates =
      listOf(
        Template.Schedule("Rent", priority = 1),
        Template.By(1_200.0, YearMonth(2024, 12), priority = 2),
      )

    assertThat(compute(data(1_000.0, food, schedules = schedules), food to templates))
      .isEqualTo(Failed(mapOf(food.id to TemplateError.DifferentPriorities(lowest = 1))))
  }

  // $100 due each March and $600 each December
  private fun twoSchedules(): Pair<List<Template.Schedule>, FakeScheduleData> {
    val schedules =
      FakeScheduleData(
        schedules =
          mutableListOf(
            testSchedule("Internet", "2024-03-15", -10_000, Yearly),
            testSchedule("Insurance", "2024-12-15", -60_000, Yearly),
          ),
      )
    val templates =
      listOf(
        Template.Schedule("Internet", priority = 1),
        Template.Schedule("Insurance", priority = 1),
      )
    return templates to schedules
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
    before: List<BudgetMonth> = emptyList(),
    schedules: ScheduleData = FakeScheduleData(),
  ): TemplateData =
    FakeTemplateData(
      month =
        if (type == Envelope) {
          envelope(january, toBudget, income, *categories)
        } else {
          tracking(toBudget, *categories)
        },
      history = before + envelope(december, toBudget = 0.0, income = 1_000.0, last),
      hideFraction = hideFraction,
      currentMonth = currentMonth,
      schedules = schedules,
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
    private val history: List<BudgetMonth>,
    override val hideFraction: Boolean,
    override val currentMonth: YearMonth,
    override val schedules: ScheduleData,
  ) : TemplateData {
    override suspend fun month(month: YearMonth): BudgetMonth? =
      (history + this.month).firstOrNull { it.month == month }

    override suspend fun monthlyAverage(category: CategoryId, months: Int): Double = -30_000.0

    override suspend fun weeklyAverage(category: CategoryId, weeks: Int): Double = -5_000.0
  }
}
