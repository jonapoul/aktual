package aktual.budget.budgeting.domain

import aktual.budget.model.Amount
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Field
import aktual.budget.model.RecurConfig
import aktual.budget.model.RecurEndMode
import aktual.budget.model.RecurFrequency
import aktual.budget.model.RuleAction
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.model.Template
import aktual.budget.model.WeekendSolveMode
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isGreaterThanOrEqualTo
import assertk.assertions.isLessThan
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

// Ported from packages/loot-core/src/server/budget/schedule-template.test.ts, where today is
// 2017-01-01 unless a test says otherwise
class ScheduleForecastTest {
  @Test
  fun `Buckets each monthly occurrence into its own month`() = runTest {
    val data = FakeScheduleData(schedules = mutableListOf(monthly("Rent", "2024-01-15", -10_000)))

    val outflow = data.outflow(YearMonth(2024, 1), template("Rent"))

    assertThat(outflow.size).isEqualTo(60)
    assertThat(outflow[0]).isEqualTo(10_000)
    assertThat(outflow[1]).isEqualTo(10_000)
    assertThat(outflow[59]).isEqualTo(10_000)
  }

  @Test
  fun `Adds an unlinked future transaction only to its own month`() = runTest {
    val data = FakeScheduleData(schedules = mutableListOf(monthly("Rent", "2024-01-15", -10_000)))
    data.paid(-5_000, "2024-03-10")

    val outflow = data.outflow(YearMonth(2024, 1), template("Rent"))

    assertThat(outflow[0]).isEqualTo(10_000)
    assertThat(outflow[2]).isEqualTo(15_000)
    assertThat(outflow[3]).isEqualTo(10_000)
  }

  @Test
  fun `Buckets a weekly schedule by each occurrence, not its monthly total`() = runTest {
    // Mondays: 5 in January 2024, 4 in February
    val data =
      FakeScheduleData(schedules = mutableListOf(schedule("Weekly", "2024-01-01", -1_000, Weekly)))

    val [entry] = scheduleEntries(listOf(template("Weekly")), JAN, CATEGORY, data)
    val outflow = data.outflow(JAN, template("Weekly"))

    assertThat(entry.target).isEqualTo(5_000)
    assertThat(entry.perOccurrence).isEqualTo(1_000)
    assertThat(outflow[0]).isEqualTo(5_000)
    assertThat(outflow[1]).isEqualTo(4_000)
  }

  @Test
  fun `Counts only future unlinked transactions when re-running a past month`() = runTest {
    val data = rent(today = "2024-09-15", nextDate = "2024-09-25")

    data.outflow(YearMonth(2024, 6), RENT)

    assertThat(data.categoryRanges.last()).isEqualTo(date("2024-09-16") to date("2029-06-01"))
  }

  @Test
  fun `Still counts unlinked spending already posted this month`() = runTest {
    val data = rent(today = "2024-09-15", nextDate = "2024-09-25")
    data.paid(-4_000, "2024-09-05")

    val budgeted = data.forecast(SEP, RENT)

    assertThat(data.categoryRanges.first()).isEqualTo(date("2024-09-01") to date("2024-09-16"))
    assertThat(data.categoryRanges.last()).isEqualTo(date("2024-09-16") to date("2029-09-01"))
    assertThat(budgeted).isEqualTo(14_000)
  }

  @Test
  fun `Doesn't count an unlinked payment of a bill due this month twice`() = runTest {
    val data = rent(today = "2024-09-26", nextDate = "2024-09-25")
    data.paid(-10_000, "2024-09-25")

    assertThat(data.forecast(SEP, RENT)).isEqualTo(10_000)
  }

  @Test
  fun `Doesn't count a linked payment made before its due date twice`() = runTest {
    val data = rent(today = "2024-09-21", nextDate = "2024-09-25")
    data.paid(-10_000, "2024-09-20", schedule = "Rent")

    assertThat(data.outflow(SEP, RENT)[0]).isEqualTo(10_000)
  }

  @Test
  fun `A late linked payment goes to last month's occurrence`() = runTest {
    val data = rent(today = "2024-09-15", nextDate = "2024-09-25")
    data.paid(-10_000, "2024-09-02", schedule = "Rent")

    // The $100 already spent and September's $100
    assertThat(data.outflow(SEP, RENT)[0]).isEqualTo(20_000)
  }

  @Test
  fun `Re-running a past month counts the larger of scheduled and actual spending`() = runTest {
    val cases =
      mapOf(
        listOf(-10_000L) to 10_000L,
        listOf(-10_000L, -4_000L) to 14_000L,
        listOf(-10_500L) to 10_500L,
        listOf(-9_500L) to 10_000L,
      )
    for ([amounts, expected] in cases) {
      val data = rent(today = "2024-09-15", nextDate = "2024-09-25")
      amounts.forEach { data.paid(it, "2024-06-25") }

      val outflow = data.outflow(YearMonth(2024, 6), RENT)

      assertThat(data.categoryRanges.first()).isEqualTo(date("2024-06-01") to date("2024-07-01"))
      assertThat(outflow[0]).isEqualTo(expected)
      assertThat(outflow[1]).isEqualTo(10_000)
    }
  }

  @Test
  fun `Budgeting ahead counts unlinked transactions from the budget month`() = runTest {
    val data = rent(today = "2024-10-20", nextDate = "2024-11-25")

    data.outflow(NOV, RENT)

    assertThat(data.categoryRanges.last()).isEqualTo(date("2024-11-01") to date("2029-11-01"))
  }

  @Test
  fun `An unpaid occurrence before the budget month counts against month 0`() = runTest {
    val data = rent(today = "2024-10-20", nextDate = "2024-10-25")

    val outflow = data.outflow(NOV, RENT)

    assertThat(outflow[0]).isEqualTo(20_000)
    assertThat(outflow[1]).isEqualTo(10_000)
  }

  @Test
  fun `A linked payment before its due date settles a pending occurrence`() = runTest {
    val data = rent(today = "2024-10-21", nextDate = "2024-10-25")
    data.paid(-10_000, "2024-10-20", schedule = "Rent")

    val outflow = data.outflow(NOV, RENT)

    assertThat(data.linkedRanges.single()).isEqualTo(date("2022-10-01") to date("2024-11-01"))
    assertThat(outflow[0]).isEqualTo(10_000)
  }

  @Test
  fun `An unlinked payment doesn't settle a pending occurrence`() = runTest {
    val data = rent(today = "2024-10-21", nextDate = "2024-10-25")
    data.paid(-10_000, "2024-10-20")

    assertThat(data.outflow(NOV, RENT)[0]).isEqualTo(20_000)
  }

  @Test
  fun `A late payment of last month's doesn't settle a pending occurrence`() = runTest {
    val data = rent(today = "2024-10-20", nextDate = "2024-10-25")
    data.paid(-10_000, "2024-10-03", schedule = "Rent")

    assertThat(data.outflow(NOV, RENT)[0]).isEqualTo(20_000)
  }

  @Test
  fun `Adds nothing extra once the previous occurrence has posted`() = runTest {
    val data = rent(today = "2024-10-26", nextDate = "2024-11-25")

    assertThat(data.outflow(NOV, RENT)[0]).isEqualTo(10_000)
  }

  @Test
  fun `Ignores occurrences missed before the real current month`() = runTest {
    val data = rent(today = "2024-10-20", nextDate = "2024-06-25")

    assertThat(data.outflow(NOV, RENT)[0]).isEqualTo(20_000)
  }

  @Test
  fun `A late payment of the previous quarter doesn't settle a pending one`() = runTest {
    // Due Jan 28, Apr 28 and Jul 28. January's was paid on Mar 12, nearer Jan 28 than Apr 28
    val quarterly =
      schedule("Rent", "2024-01-28", -30_000, Monthly, interval = 3, nextDate = date("2024-04-28"))
    val data = FakeScheduleData(today = date("2024-04-20"), schedules = mutableListOf(quarterly))
    data.paid(-30_000, "2024-03-12", schedule = "Rent")

    // April's pending $300 and July's
    assertThat(data.outflow(YearMonth(2024, 7), RENT)[0]).isEqualTo(60_000)
  }

  @Test
  fun `A bill paid in parts only settles its occurrence once`() = runTest {
    // Due Oct 12 and Oct 26, and the Oct 12 bill was paid in two parts
    val fortnightly =
      schedule("Rent", "2024-09-28", -10_000, Weekly, interval = 2, nextDate = date("2024-10-12"))
    val data = FakeScheduleData(today = date("2024-10-10"), schedules = mutableListOf(fortnightly))
    data.paid(-5_000, "2024-10-09", schedule = "Rent")
    data.paid(-5_000, "2024-10-10", schedule = "Rent")

    // Oct 26 pending, Nov 9 and Nov 23
    assertThat(data.outflow(NOV, RENT)[0]).isEqualTo(30_000)
  }

  @Test
  fun `Budgets November in full when October's rent is still unpaid`() = runTest {
    val data = rent(today = "2024-10-20", nextDate = "2024-10-25")

    assertThat(data.forecast(NOV, RENT, balance = 10_000)).isEqualTo(10_000)
  }

  @Test
  fun `Budgets the exact amount for a single monthly schedule`() = runTest {
    val data = FakeScheduleData(schedules = mutableListOf(monthly("Rent", "2024-01-15", -10_000)))

    assertThat(data.forecast(JAN, RENT)).isEqualTo(10_000)
  }

  @Test
  fun `Never projects a negative balance across two schedules in a category`() = runTest {
    val data =
      FakeScheduleData(
        schedules =
          mutableListOf(
            monthly("Monthly", "2024-01-15", -10_000),
            schedule("Yearly", "2024-12-15", -60_000, Yearly),
          ),
      )
    val templates = arrayOf(template("Monthly"), template("Yearly"))

    val budgeted = data.forecast(JAN, *templates)
    val outflow = data.outflow(JAN, *templates)

    assertThat(outflow.lowestBalance(start = 0, budgeted)).isGreaterThanOrEqualTo(0)
    assertThat(outflow.lowestBalance(start = 0, budgeted - 1)).isLessThan(0)
  }

  @Test
  fun `Covers a schedule due this month in full`() = runTest {
    val data =
      FakeScheduleData(schedules = mutableListOf(schedule("Due", "2024-01-15", -60_000, Yearly)))

    assertThat(data.forecast(JAN, template("Due"))).isEqualTo(60_000)
  }

  @Test
  fun `Budgets full schedules separately from the forecast`() = runTest {
    val data =
      FakeScheduleData(
        schedules =
          mutableListOf(
            schedule("Full", "2024-12-15", -60_000, Yearly),
            monthly("Smooth", "2024-01-15", -10_000),
          ),
      )

    // The full schedule isn't due this month
    assertThat(data.forecast(JAN, template("Full", full = true), template("Smooth")))
      .isEqualTo(10_000)
  }

  @Test
  fun `Doesn't fund a full bill due this month twice`() = runTest {
    val data =
      FakeScheduleData(
        schedules =
          mutableListOf(
            schedule("Full", "2024-01-20", -60_000, Yearly),
            monthly("Smooth", "2024-01-15", -10_000),
          ),
      )

    assertThat(data.forecast(JAN, template("Full", full = true), template("Smooth")))
      .isEqualTo(70_000)
  }

  @Test
  fun `Never underfunds two yearly schedules due in different months`() = runTest {
    // actualbudget/actual#6513
    val data =
      FakeScheduleData(
        schedules =
          mutableListOf(
            schedule("Bill A", "2025-02-15", -10_000, Yearly),
            schedule("Bill B", "2025-03-15", -9_000, Yearly),
          ),
      )
    val templates = arrayOf(template("Bill A"), template("Bill B"))
    val month = YearMonth(2025, 1)

    val budgeted = data.forecast(month, *templates, balance = 8_000)
    val outflow = data.outflow(month, *templates)

    assertThat(outflow.lowestBalance(start = 8_000, budgeted)).isGreaterThanOrEqualTo(0)
  }

  @Test
  fun `Applies a percent adjustment`() = runTest {
    val data = FakeScheduleData(schedules = mutableListOf(monthly("Bill", "2024-08-15", -10_000)))
    val template = template("Bill", adjustment = 10.0, type = Template.AdjustmentType.Percent)

    assertThat(data.forecast(AUG, template)).isEqualTo(11_000)
  }

  @Test
  fun `Applies a fixed adjustment`() = runTest {
    val data = FakeScheduleData(schedules = mutableListOf(monthly("Bill", "2024-08-15", -10_000)))
    val template = template("Bill", adjustment = 5.0, type = Template.AdjustmentType.Fixed)

    assertThat(data.forecast(AUG, template)).isEqualTo(10_500)
  }

  @Test
  fun `Budgets nothing for a completed schedule without payments`() = runTest {
    val completed = monthly("Bill", "2024-08-15", -10_000).copy(isCompleted = true)
    val data = FakeScheduleData(schedules = mutableListOf(completed))

    assertThat(data.forecast(AUG, template("Bill"))).isEqualTo(0)
  }

  @Test
  fun `Keeps meeting the deadline for a schedule every 360 days`() = runTest {
    // actualbudget/actual#6644: $500 due 2026-05-15 with $100 saved, so $100 a month to May
    val data =
      FakeScheduleData(
        schedules = mutableListOf(schedule("Bill", "2026-05-15", -50_000, Daily, interval = 360)),
      )

    assertThat(data.forecast(YearMonth(2026, 2), template("Bill"), balance = 10_000))
      .isEqualTo(10_000)
  }

  @Test
  fun `Budgets nothing while the category holds more than its bills need`() = runTest {
    val data =
      FakeScheduleData(schedules = mutableListOf(schedule("Bill", "2024-03-15", -120_000, Yearly)))

    assertThat(data.forecast(JAN, template("Bill"), balance = 500_000)).isEqualTo(0)
    assertThat(data.forecast(JAN, template("Bill"), balance = 10_000_000)).isEqualTo(0)
  }

  @Test
  fun `Tracking budgets budget nothing ahead of a later bill`() = runTest {
    val data =
      FakeScheduleData(schedules = mutableListOf(schedule("Bill", "2024-12-15", -12_000, Yearly)))

    assertThat(data.forecast(JAN, template("Bill"), isTracking = true)).isEqualTo(0)
  }

  @Test
  fun `Tracking budgets budget a bill in full in its month`() = runTest {
    val data =
      FakeScheduleData(schedules = mutableListOf(schedule("Bill", "2024-12-15", -12_000, Yearly)))

    assertThat(data.forecast(YearMonth(2024, 12), template("Bill"), isTracking = true))
      .isEqualTo(12_000)
  }

  @Test
  fun `Saves up evenly for monthly bills that start a few months out`() = runTest {
    val data =
      FakeScheduleData(
        schedules =
          mutableListOf(
            monthly("Bill A", "2026-10-22", -10_000),
            monthly("Bill B", "2026-10-22", -9_000),
          ),
      )

    // $190 due in October, saved over August, September and October
    assertThat(data.forecast(YearMonth(2026, 8), template("Bill A"), template("Bill B")))
      .isEqualTo(6_334)
  }

  @Test
  fun `Catches up on yearly bills alongside a monthly one`() = runTest {
    val data =
      FakeScheduleData(
        schedules =
          mutableListOf(
            monthly("Monthly", "2026-10-01", -100_000),
            schedule("Yearly 1", "2027-02-01", -500_000, Yearly),
            schedule("Yearly 2", "2027-04-01", -500_000, Yearly),
          ),
      )
    val templates = arrayOf(template("Monthly"), template("Yearly 1"), template("Yearly 2"))

    // $17,000 due October through April, over those seven months
    assertThat(data.forecast(YearMonth(2026, 10), *templates)).isEqualTo(242_858)
  }

  @Test
  fun `Only budgets the splits assigned to the category`() = runTest {
    // A paycheck-style schedule split into $30 for this category and a remainder with only a payee
    val actions =
      listOf(
        RuleAction(
          op = RuleAction.Op.SetSplitAmount,
          value = JsonPrimitive(-3_000),
          options = RuleAction.Options(method = RuleAction.Method.FixedAmount, splitIndex = 1),
        ),
        RuleAction(
          op = RuleAction.Op.Set,
          field = Field.Category,
          value = JsonPrimitive(CATEGORY.id.value),
          type = RuleAction.Type.Id,
          options = RuleAction.Options(splitIndex = 1),
        ),
        RuleAction(
          op = RuleAction.Op.SetSplitAmount,
          value = JsonNull,
          options = RuleAction.Options(method = RuleAction.Method.Remainder, splitIndex = 2),
        ),
        RuleAction(
          op = RuleAction.Op.Set,
          field = Field.Payee,
          value = JsonPrimitive("other-payee"),
          type = RuleAction.Type.Id,
          options = RuleAction.Options(splitIndex = 2),
        ),
      )
    val split = monthly("Pay", "2024-08-01", -10_000).copy(actions = actions)
    val data = FakeScheduleData(schedules = mutableListOf(split))

    assertThat(data.forecast(AUG, template("Pay"))).isEqualTo(3_000)
  }

  @Test
  fun `Finds the smallest contribution for a single one-time bill`() {
    val outflow = LongArray(60)
    outflow[30] = 60_000

    val contribution = solveForecast(0, outflow, 0)

    assertThat(contribution * 31).isGreaterThanOrEqualTo(60_000)
    assertThat((contribution - 1) * 31).isLessThan(60_000)
  }

  @Test
  fun `Picks the month with the larger cumulative threshold`() {
    val outflow = LongArray(60)
    outflow[0] = 100
    outflow[59] = 8_940 - 100

    val contribution = solveForecast(0, outflow, 0)

    assertThat(contribution).isEqualTo(149)
    assertThat(outflow.lowestBalance(start = 0, contribution)).isGreaterThanOrEqualTo(0)
  }

  @Test
  fun `Budgets the steady rate once a category holds exactly what its bills need`() {
    assertThat(solveForecast(75_000, yearlyBills(0), 15_000)).isEqualTo(15_000)
  }

  @Test
  fun `Solver budgets nothing while the category holds more than its bills need`() {
    assertThat(solveForecast(500_000, yearlyBills(0), 15_000)).isEqualTo(0)
    assertThat(solveForecast(10_000_000, yearlyBills(0), 15_000)).isEqualTo(0)
  }

  @Test
  fun `Covers only what a small surplus doesn't`() {
    assertThat(solveForecast(80_000, yearlyBills(0), 15_000)).isEqualTo(10_000)
  }

  @Test
  fun `Uses up a surplus, then settles at the steady rate`() {
    var balance = 500_000L
    val contributions = mutableListOf<Long>()
    for (month in 0 until 72) {
      val outflow = yearlyBills(month)
      val contribution = solveForecast(balance, outflow, 15_000)
      contributions += contribution
      balance += contribution - outflow[0]
      assertThat(balance).isGreaterThanOrEqualTo(0)
    }

    val firstPaid = contributions.indexOfFirst { it > 0 }
    assertThat(firstPaid).isGreaterThan(24)
    assertThat(contributions.take(firstPaid).all { it == 0L }).isTrue()
    assertThat(contributions.drop(firstPaid + 1).all { it == 15_000L }).isTrue()
  }

  @Test
  fun `Catches up faster than the steady rate when the category is short`() {
    assertThat(solveForecast(0, yearlyBills(0), 15_000)).isEqualTo(40_000)
  }

  @Test
  fun `Spreads the catch-up evenly up to the first bill`() {
    var balance = 0L
    val contributions = mutableListOf<Long>()
    for (month in 0 until 6) {
      val outflow = LongArray(60) { if (month + it >= 2) 19_000 else 0 }
      val contribution = solveForecast(balance, outflow, 19_000)
      contributions += contribution
      balance += contribution - outflow[0]
      assertThat(balance).isGreaterThanOrEqualTo(0)
    }
    assertThat(contributions).isEqualTo(listOf(6_334L, 6_333L, 6_333L, 19_000L, 19_000L, 19_000L))
  }

  private fun rent(today: String, nextDate: String) =
    FakeScheduleData(
      today = date(today),
      schedules = mutableListOf(monthly("Rent", "2024-01-25", -10_000, nextDate = date(nextDate))),
    )

  private fun FakeScheduleData.paid(amount: Long, date: String, schedule: String? = null) {
    transactions +=
      ScheduleTransaction(date(date), schedule?.let(::ScheduleId), amount, CATEGORY.id)
  }

  private suspend fun FakeScheduleData.forecast(
    month: YearMonth,
    vararg templates: Template.Schedule,
    balance: Long = 0,
    isTracking: Boolean = false,
  ): Long = forecastSchedules(templates.toList(), month, balance, CATEGORY, isTracking, this)

  private suspend fun FakeScheduleData.outflow(
    month: YearMonth,
    vararg templates: Template.Schedule,
  ): LongArray {
    val entries = scheduleEntries(templates.toList(), month, CATEGORY, this)
    return monthlyOutflow(entries, emptyList(), month, CATEGORY, this)
  }

  // The lowest the balance gets when [contribution] goes in every month
  private fun LongArray.lowestBalance(start: Long, contribution: Long): Long {
    var balance = start
    var lowest = Long.MAX_VALUE
    for (outflow in this) {
      balance += contribution - outflow
      lowest = minOf(lowest, balance)
    }
    return lowest
  }

  // $1,200 due each March and $600 each September, from January
  private fun yearlyBills(startMonth: Int) =
    LongArray(60) {
      when ((startMonth + it) % 12) {
        2 -> 120_000
        8 -> 60_000
        else -> 0
      }
    }

  private companion object {
    val JAN = YearMonth(2024, 1)
    val AUG = YearMonth(2024, 8)
    val SEP = YearMonth(2024, 9)
    val NOV = YearMonth(2024, 11)
    val RENT = template("Rent")

    val CATEGORY =
      CategoryMonth(
        id = CategoryId("1"),
        name = "Test Category",
        group = CategoryGroupId("group"),
        isIncome = false,
        isHidden = false,
        budgeted = Amount.Zero,
        spent = Amount.Zero,
        balance = Amount.Zero,
        carryover = false,
      )

    fun date(value: String) = LocalDate.parse(value)

    fun template(
      name: String,
      full: Boolean = false,
      adjustment: Double? = null,
      type: Template.AdjustmentType? = null,
    ) =
      Template.Schedule(
        name,
        full = full,
        adjustment = adjustment,
        adjustmentType = type,
        priority = 0,
      )

    fun monthly(name: String, start: String, amount: Long, nextDate: LocalDate? = null) =
      schedule(name, start, amount, RecurFrequency.Monthly, nextDate = nextDate)

    fun schedule(
      name: String,
      start: String,
      amount: Long,
      frequency: RecurFrequency,
      interval: Int = 1,
      nextDate: LocalDate? = null,
    ) =
      TemplateSchedule(
        id = ScheduleId(name),
        name = name,
        rule = RuleId("rule-$name"),
        isCompleted = false,
        nextDate = nextDate,
        date =
          ScheduleDate.Recurring(
            RecurConfig(
              frequency = frequency,
              start = date(start),
              interval = interval,
              patterns = emptyList(),
              skipWeekend = false,
              endMode = RecurEndMode.Never,
              weekendSolveMode = WeekendSolveMode.Before,
            ),
          ),
        amount = amount,
        actions = emptyList(),
      )
  }
}
