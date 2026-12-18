package aktual.budget.budgeting.domain

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.buildDatabase
import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.dao.RuleContextDao
import aktual.budget.db.dao.RulesDao
import aktual.budget.db.dao.ScheduleDao
import aktual.budget.model.Amount
import aktual.budget.model.BudgetId
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.RecurConfig
import aktual.budget.model.ScheduleId
import aktual.budget.model.Template
import aktual.budget.model.nextDate
import aktual.budget.model.nextDateAfter
import aktual.budget.rules.domain.TransactionRulesLoaderImpl
import aktual.budget.rules.domain.toRecurConfigOrNull
import aktual.test.TestCoroutineContexts
import aktual.test.inMemoryDriverFactory
import app.cash.sqldelight.db.SqlDriver
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.Json

// packages/loot-core/src/server/budget/schedule-template.db.test.ts: the forecast against a real
// database, so the schedules and transactions come through the real queries
internal class ScheduleTemplateDataTest {
  @Test
  fun `Ignores payments dated after today when re-running a past month`() = runDbTest {
    today = date("2024-09-15")
    val rent = rent()
    pay(rent, "2024-06-25")
    pay(rent, "2024-09-25")
    pay(rent, "2024-10-25")

    assertThat(forecast(YearMonth(2024, 6), rent.template)).isEqualTo(10_000)
  }

  @Test
  fun `Ignores future payments when budgeting the current month`() = runDbTest {
    today = date("2024-09-15")
    val rent = rent()
    pay(rent, "2024-09-25")
    pay(rent, "2024-10-25")

    assertThat(forecast(YearMonth(2024, 9), rent.template)).isEqualTo(10_000)
  }

  @Test
  fun `A bill paid early last month isn't charged when budgeting ahead`() = runDbTest {
    // Due on the 1st, and November's was paid on Oct 25. December's is saved over two months
    today = date("2024-10-26")
    val rent = rent(start = "2024-01-01")
    pay(rent, "2024-10-01")
    pay(rent, "2024-10-25")

    assertThat(forecast(YearMonth(2024, 11), rent.template)).isEqualTo(5_000)
  }

  @Test
  fun `A bill paid early last month isn't charged when budgeting this month`() = runDbTest {
    today = date("2024-10-15")
    val rent = rent(start = "2024-01-01")
    pay(rent, "2024-09-29")

    assertThat(forecast(YearMonth(2024, 10), rent.template)).isEqualTo(5_000)
  }

  @Test
  fun `Reserves an unposted one-time bill from an earlier month when budgeting ahead`() =
    runDbTest {
      // Bill A ($100, Oct 1) hasn't posted, so the $153.34 carried in still has to pay it
      today = date("2026-09-22")
      val bills = oneTimeBills()

      assertThat(forecast(YearMonth(2026, 11), *bills.templates(), balance = 15_334))
        .isEqualTo(3_666)
    }

  @Test
  fun `Doesn't reserve a one-time bill from an earlier month once it's posted`() = runDbTest {
    today = date("2026-09-22")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-01")

    assertThat(forecast(YearMonth(2026, 11), *bills.templates(), balance = 5_334)).isEqualTo(3_666)
  }

  @Test
  fun `Still reserves a one-time bill paid from another category`() = runDbTest {
    today = date("2026-09-22")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-01", category = OTHER)

    assertThat(forecast(YearMonth(2026, 11), *bills.templates(), balance = 15_334)).isEqualTo(3_666)
  }

  @Test
  fun `Covers a one-time bill that posted and completed this month`() = runDbTest {
    // $75 came into October, so it still owes the $25 the payment overspent
    today = date("2026-10-03")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-01")
    complete(bills.a)

    assertThat(forecast(OCT, bills.a.template, balance = 7_500)).isEqualTo(2_500)
    assertThat(forecast(OCT, bills.a.template.copy(full = true), balance = 7_500)).isEqualTo(2_500)
  }

  @Test
  fun `Asks a past month the same before and after a schedule completes`() = runDbTest {
    // From August, Bill A is $100 two months out and Bill B $90 three months out
    today = date("2026-10-03")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-01")
    complete(bills.a)

    assertThat(forecast(YearMonth(2026, 8), *bills.templates())).isEqualTo(4_750)
  }

  @Test
  fun `Counts a completed schedule's payment dated later this month`() = runDbTest {
    today = date("2026-10-03")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-20")
    complete(bills.a)

    assertThat(forecast(OCT, bills.a.template, balance = 7_500)).isEqualTo(2_500)
  }

  @Test
  fun `Reserves a completed bill paid outside this category when budgeting ahead`() = runDbTest {
    today = date("2026-10-07")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-01", category = null)
    complete(bills.a)

    assertThat(forecast(YearMonth(2026, 11), *bills.templates(), balance = 15_334)).isEqualTo(3_666)
  }

  @Test
  fun `Counts a completed bill whose payment is dated after today`() = runDbTest {
    today = date("2026-10-07")
    val bills = oneTimeBills()
    pay(bills.b, "2026-11-01", amount = -9_000)
    complete(bills.b)

    assertThat(forecast(YearMonth(2026, 11), bills.b.template, balance = 5_334)).isEqualTo(3_666)
  }

  @Test
  fun `Ignores a schedule completed long ago`() = runDbTest {
    // Completed in June 2024, but the rule still gives a date every month
    today = date("2024-06-01")
    val rent = rent()
    complete(rent)
    today = date("2026-10-27")

    assertThat(forecast(OCT, rent.template)).isEqualTo(0)
  }

  @Test
  fun `A posted full payment isn't this month's spending`() = runDbTest {
    // Bill A is budgeted in full and paid Oct 1. Bill B is spread over October and November
    today = date("2026-10-10")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-01")

    assertThat(forecast(OCT, bills.a.template.copy(full = true), bills.b.template))
      .isEqualTo(10_000 + 4_500)
  }

  @Test
  fun `Counts a completed schedule up to a payment entered after its next date`() = runDbTest {
    // Completed on Jun 1 with its next date Jun 25, after July's and August's were entered early
    today = date("2024-06-01")
    val rent = rent()
    for (day in listOf("2024-04-25", "2024-05-25", "2024-07-25", "2024-08-25")) pay(rent, day)
    complete(rent)
    today = date("2024-08-01")

    assertThat(forecast(YearMonth(2024, 8), rent.template)).isEqualTo(10_000)
  }

  @Test
  fun `Reserves nothing for a completed schedule when budgeting ahead`() = runDbTest {
    today = date("2026-10-03")
    val bills = oneTimeBills()
    pay(bills.a, "2026-10-01")
    complete(bills.a)

    assertThat(forecast(YearMonth(2026, 11), *bills.templates(), balance = 5_334)).isEqualTo(3_666)
  }

  @Test
  fun `Budgets a past one-time bill when no other schedule is left`() = runDbTest {
    today = date("2026-09-22")
    val bills = oneTimeBills()

    assertThat(forecast(YearMonth(2026, 11), bills.a.template, balance = 5_000)).isEqualTo(5_000)
  }

  @Test
  fun `Reserves a bill whose payment isn't categorized yet when budgeting ahead`() = runDbTest {
    today = date("2026-10-26")
    val rent = rent(start = "2026-10-22")
    pay(rent, "2026-10-22", category = null)
    advance(rent)

    assertThat(forecast(YearMonth(2026, 11), rent.template, balance = 10_000)).isEqualTo(10_000)
  }

  @Test
  fun `Doesn't reserve a skipped occurrence when budgeting ahead`() = runDbTest {
    today = date("2026-10-26")
    val rent = rent(start = "2026-10-22")
    advance(rent)

    assertThat(forecast(YearMonth(2026, 11), rent.template, balance = 10_000)).isEqualTo(0)
  }

  @Test
  fun `Reserves a bill that hasn't posted yet this month when budgeting ahead`() = runDbTest {
    today = date("2026-10-20")
    val rent = rent(start = "2026-10-22")

    assertThat(forecast(YearMonth(2026, 11), rent.template, balance = 10_000)).isEqualTo(10_000)
  }

  @Test
  fun `A payment shortly before the first occurrence settles it`() = runDbTest {
    today = date("2024-10-26")
    val rent = rent(start = "2024-11-01")
    pay(rent, "2024-10-25")

    assertThat(forecast(YearMonth(2024, 11), rent.template)).isEqualTo(5_000)
  }

  @Test
  fun `A yearly bill paid before its start is still funded in its month`() = runDbTest {
    for (day in listOf("2026-12-05", "2027-03-05")) {
      today = date(day)
      val bill = yearlyBill()
      pay(bill, "2026-03-15", amount = -12_000)

      assertThat(forecast(YearMonth(2027, 3), bill.template, balance = 9_000)).isEqualTo(3_000)
      run("DELETE FROM transactions")
    }
  }

  @Test
  fun `An unpaid full bill's funding isn't surplus when budgeting ahead`() = runDbTest {
    // Rent is budgeted in full, and October's hasn't posted. Insurance needs $100 a month
    today = date("2026-10-20")
    val rent = rent(start = "2026-01-25")
    val insurance = insurance()
    val templates = arrayOf(rent.template.copy(full = true), insurance.template)

    assertThat(forecast(YearMonth(2026, 11), *templates, balance = 10_000)).isEqualTo(20_000)

    pay(rent, "2026-10-20")
    assertThat(forecast(YearMonth(2026, 11), *templates)).isEqualTo(20_000)
  }

  @Test
  fun `A schedule without an amount is budgeted as nothing`() = runDbTest {
    today = date("2024-09-15")
    val rent = rent()
    val utilities = utilities()
    val adjusted =
      utilities.template.copy(adjustment = 5.0, adjustmentType = Template.AdjustmentType.Fixed)

    assertThat(forecast(SEP, rent.template, utilities.template)).isEqualTo(10_000)
    assertThat(forecast(SEP, rent.template, adjusted)).isEqualTo(10_000)
  }

  private class Bill(
    val id: ScheduleId,
    val amount: Long,
    val template: Template.Schedule,
    val config: RecurConfig?,
  )

  private class OneTimeBills(val a: Bill, val b: Bill) {
    fun templates() = arrayOf(a.template, b.template)
  }

  private class DbScope(database: BudgetDatabase, private val driver: SqlDriver) {
    var today: LocalDate = LocalDate(2017, 1, 1)
    private val contexts = TestCoroutineContexts(EmptyCoroutineContext)
    private val budgetDao = BudgetDao(database, contexts)
    private val scheduleDao = ScheduleDao(database)
    private val rules =
      TransactionRulesLoaderImpl(RulesDao(database), RuleContextDao(database)) { "id" }
    private var nextId = 0

    suspend fun rent(start: String = "2024-01-25") = schedule("Rent", -10_000, recurring(start))

    suspend fun oneTimeBills() =
      OneTimeBills(
        a = schedule("Bill A", -10_000, "\"2026-10-01\""),
        b = schedule("Bill B", -9_000, "\"2026-11-01\""),
      )

    suspend fun yearlyBill() =
      schedule("Yearly bill $nextId", -12_000, recurring("2027-03-15", frequency = "yearly"))

    suspend fun insurance() =
      schedule("Insurance", -120_000, recurring("2027-10-01", frequency = "yearly"))

    suspend fun utilities() = schedule("Utilities", amount = null, recurring("2024-01-07"))

    // createSchedule() in packages/loot-core/src/server/schedules/app.ts, which works out the next
    // date from today
    private suspend fun schedule(name: String, amount: Long?, date: String): Bill {
      val id = "schedule${nextId++}"
      val config = Json.parseToJsonElement(date).toRecurConfigOrNull()
      val nextDate = config?.nextDate(today) ?: LocalDate.parse(date.trim('"'))
      val amountCondition = amount?.let { """{"op":"is","field":"amount","value":$it},""" }
      val conditions =
        """[{"op":"is","field":"account","value":"account1"},${amountCondition.orEmpty()}""" +
          """{"op":"is","field":"date","value":$date}]"""
      val actions = """[{"op":"link-schedule","value":"$id"}]"""
      run(
        "INSERT INTO rules(id, conditions, actions, tombstone) " +
          "VALUES ('rule-$id', '$conditions', '$actions', 0)",
      )
      run(
        "INSERT INTO schedules(id, rule, name, completed, tombstone) " +
          "VALUES ('$id', 'rule-$id', '$name', 0, 0)",
      )
      run(
        "INSERT INTO schedules_next_date(id, schedule_id, local_next_date, local_next_date_ts, " +
          "base_next_date, base_next_date_ts, tombstone) VALUES ('next-$id', '$id', " +
          "${nextDate.repr()}, 1, ${nextDate.repr()}, 1, 0)",
      )
      val template = Template.Schedule(name, scheduleId = ScheduleId(id), priority = 0)
      return Bill(ScheduleId(id), amount ?: 0, template, config)
    }

    suspend fun complete(bill: Bill) =
      run("UPDATE schedules SET completed = 1 WHERE id = '${bill.id.value}'")

    // setNextDate() with advance, as skipping the next date does
    suspend fun advance(bill: Bill) {
      val schedule = scheduleDao.getAll().single { it.id == bill.id }
      val next = requireNotNull(bill.config?.nextDateAfter(requireNotNull(schedule.next_date)))
      run(
        "UPDATE schedules_next_date SET local_next_date = ${next.repr()}, " +
          "base_next_date = ${next.repr()} WHERE schedule_id = '${bill.id.value}'",
      )
    }

    suspend fun pay(
      bill: Bill,
      date: String,
      amount: Long = bill.amount,
      category: CategoryId? = CATEGORY.id,
    ) {
      val categoryValue = category?.let { "'${it.value}'" } ?: "NULL"
      run(
        "INSERT INTO transactions(id, acct, category, amount, date, schedule, isParent, " +
          "isChild, tombstone) VALUES ('t${nextId++}', 'account1', $categoryValue, $amount, " +
          "${date(date).repr()}, '${bill.id.value}', 0, 0, 0)",
      )
    }

    suspend fun forecast(
      month: YearMonth,
      vararg templates: Template.Schedule,
      balance: Long = 0,
    ): Long {
      val schedules = scheduleDao.getAll().mapNotNull { it.toTemplateSchedule() }
      val data = BudgetScheduleData(schedules, today, budgetDao, rules)
      return forecastSchedules(templates.toList(), month, balance, CATEGORY, false, data)
    }

    suspend fun run(sql: String) {
      driver.execute(identifier = null, sql = sql, parameters = 0).await()
    }
  }

  private fun runDbTest(action: suspend DbScope.() -> Unit) = runTest {
    val driver = inMemoryDriverFactory().create(BudgetId("abc-123"), server = null)
    driver.use {
      val scope = DbScope(buildDatabase(driver), driver)
      SETUP.forEach { sql -> scope.run(sql) }
      scope.action()
    }
  }

  private companion object {
    val OCT = YearMonth(2026, 10)
    val SEP = YearMonth(2024, 9)
    val OTHER = CategoryId("other")

    val CATEGORY =
      CategoryMonth(
        id = CategoryId("rent"),
        name = "Rent",
        group = CategoryGroupId("bills"),
        isIncome = false,
        isHidden = false,
        budgeted = Amount.Zero,
        spent = Amount.Zero,
        balance = Amount.Zero,
        carryover = false,
      )

    @Suppress("MaxLineLength")
    val SETUP =
      listOf(
        "INSERT INTO category_groups(id, name, is_income, sort_order) VALUES ('bills', 'Bills', 0, 1)",
        "INSERT INTO categories(id, name, is_income, cat_group, sort_order) VALUES ('rent', 'Rent', 0, 'bills', 1)",
        "INSERT INTO categories(id, name, is_income, cat_group, sort_order) VALUES ('other', 'Other', 0, 'bills', 2)",
        "INSERT INTO category_mapping(id, transferId) VALUES ('rent', 'rent'), ('other', 'other')",
        "INSERT INTO accounts(id, name, offbudget) VALUES ('account1', 'Checking', 0)",
      )

    fun date(value: String) = LocalDate.parse(value)

    fun LocalDate.repr(): Int = year * 10_000 + month.ordinal.plus(1) * 100 + day

    fun recurring(start: String, frequency: String = "monthly") =
      """{"start":"$start","frequency":"$frequency","interval":1,"patterns":[],""" +
        """"skipWeekend":false,"weekendSolveMode":"after","endMode":"never"}"""
  }
}
