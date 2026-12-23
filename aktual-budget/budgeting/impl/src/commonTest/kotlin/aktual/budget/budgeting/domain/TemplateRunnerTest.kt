package aktual.budget.budgeting.domain

import aktual.budget.budgeting.domain.TemplateOutcome.Applied
import aktual.budget.db.BudgetDatabase
import aktual.budget.db.buildDatabase
import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.DatabaseTables.CATEGORIES
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.db.dao.RuleContextDao
import aktual.budget.db.dao.RulesDao
import aktual.budget.db.dao.ScheduleDao
import aktual.budget.db.dao.SyncDao
import aktual.budget.model.Amount
import aktual.budget.model.BudgetId
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Goal
import aktual.budget.model.LocalChange
import aktual.budget.model.SyncedPrefKey
import aktual.budget.model.Template
import aktual.budget.model.TemplateJson
import aktual.budget.rules.domain.TransactionRulesLoaderImpl
import aktual.budget.utils.BudgetSync
import aktual.core.utils.Calendar
import aktual.test.FakeBudgetFormatPreferences
import aktual.test.TestCoroutineContexts
import aktual.test.inMemoryDriverFactory
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.use
import assertk.all
import assertk.assertThat
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.prop
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

// packages/loot-core/src/server/budget/goal-template.test.ts applyMultipleCategoryTemplates
internal class TemplateRunnerTest {
  @Test
  fun `Budgets from note templates and stores them`() = runRunnerTest {
    note(CAT1, "Groceries\n#template 50")

    val outcome = runner.applyMonth(FEB, overwrite = false)

    assertThat(outcome).isInstanceOf<Applied>().all {
      prop(Applied::count).isEqualTo(1)
      prop(Applied::token).isNotNull()
      prop(Applied::pastTargets).isEmpty()
    }
    assertThat(syncCalls.size).isEqualTo(1)
    assertThat(budgeted(CAT1)).isEqualTo(Amount(5_000))
    assertThat(goal(CAT1)).isEqualTo(Goal(Amount(5_000), isLongTerm = false))
    assertThat(stored(CAT1))
      .isEqualTo(listOf(Template.Simple(50.0, priority = 0, description = "Groceries")))
  }

  @Test
  fun `Undoing keeps the stored templates`() = runRunnerTest {
    note(CAT1, "#template 50")

    val outcome = runner.applyMonth(FEB, overwrite = false) as Applied
    invoke(requireNotNull(outcome.token).changes)

    assertThat(budgeted(CAT1)).isEqualTo(Zero)
    assertThat(goal(CAT1)).isNull()
    assertThat(stored(CAT1)).isEqualTo(listOf(Template.Simple(50.0, priority = 0)))
  }

  @Test
  fun `Automations ignore their notes`() = runRunnerTest {
    val templates = TemplateJson.encode(listOf(Template.Simple(20.0, priority = 0)))
    val settings = """{"source":"ui"}"""
    run(
      "UPDATE categories SET goal_def = '$templates', template_settings = '$settings' " +
        "WHERE id = 'cat1'",
    )
    note(CAT1, "#template 50")

    runner.applyMonth(FEB, overwrite = false)

    assertThat(budgeted(CAT1)).isEqualTo(Amount(2_000))
    assertThat(syncCalls.single().filter { it.dataset == CATEGORIES }).isEmpty()
  }

  @Test
  fun `Notes without templates clear what was stored`() = runRunnerTest {
    note(CAT1, "#template 50")
    runner.applyMonth(FEB, overwrite = false)
    note(CAT1, "Just a note")

    runner.applyMonth(FEB, overwrite = true)

    assertThat(stored(CAT1)).isNull()
    assertThat(goal(CAT1)).isNull()
  }

  @Test
  fun `Errors budget nothing`() = runRunnerTest {
    note(CAT1, "#template 50")
    note(CAT2, "#template broken template")

    val outcome = runner.applyMonth(FEB, overwrite = false)

    assertThat(outcome)
      .isInstanceOf<TemplateOutcome.Failed>()
      .transform { failed -> failed.errors.map { it.category } }
      .isEqualTo(listOf("cat2"))
    assertThat(budgeted(CAT1)).isEqualTo(Zero)
    assertThat(syncCalls.single().map { it.dataset }.toSet()).containsOnly(CATEGORIES)
  }

  @Test
  fun `Overwrites one category`() = runRunnerTest {
    note(CAT1, "#template 50")
    note(CAT2, "#template 30")
    run("INSERT INTO zero_budgets(id, month, category, amount) VALUES ('b', 202402, 'cat1', 100)")

    runner.applyCategory(FEB, CAT1)

    assertThat(budgeted(CAT1)).isEqualTo(Amount(5_000))
    assertThat(budgeted(CAT2)).isEqualTo(Zero)
  }

  @Test
  fun `Overwrites a group's visible categories`() = runRunnerTest {
    run("INSERT INTO category_groups(id, name, is_income, sort_order) VALUES ('g2', 'g2', 0, 3)")
    run(
      "INSERT INTO categories(id, name, is_income, cat_group, sort_order) VALUES ('cat4', 'cat4', 0, 'g2', 1)",
    )
    run("INSERT INTO category_mapping(id, transferId) VALUES ('cat4', 'cat4')")
    run("UPDATE categories SET hidden = 1 WHERE id = 'cat2'")
    note(CAT1, "#template 50")
    note(CAT2, "#template 30")
    note(CAT4, "#template 10")

    runner.applyGroup(FEB, GROUP1)

    assertThat(budgeted(CAT1)).isEqualTo(Amount(5_000))
    assertThat(budgeted(CAT2)).isEqualTo(Zero)
    assertThat(budgeted(CAT4)).isEqualTo(Zero)
  }

  @Test
  fun `Checking changes nothing`() = runRunnerTest {
    note(CAT1, "#template 50")
    assertThat(runner.check(FEB)).isEqualTo(Passed)

    note(CAT2, "#template broken template")
    assertThat(runner.check(FEB)).isInstanceOf<TemplateOutcome.Failed>()
    assertThat(syncCalls).isEmpty()
  }

  @Test
  fun `Averages the months and weeks before`() = runRunnerTest {
    note(CAT1, "#template average 3 months")
    note(CAT2, "#template average 4 weeks on Monday")
    transaction("t1", 20231115, amount = -300)
    transaction("t2", 20231215, amount = -600)
    transaction("t3", 20240115, amount = -900)
    // Only the last week counts, as the category had nothing before it
    transaction("t4", 20240128, amount = -700, category = CAT2)

    runner.applyMonth(FEB, overwrite = false)

    assertThat(budgeted(CAT1)).isEqualTo(Amount(600))
    // February 2024 has four Mondays
    assertThat(budgeted(CAT2)).isEqualTo(Amount(2_800))
  }

  @Test
  fun `Long-term goals are flagged`() = runRunnerTest {
    note(CAT1, "#goal 1000")

    runner.applyMonth(FEB, overwrite = false)

    assertThat(goal(CAT1)).isEqualTo(Goal(Amount(100_000), isLongTerm = true))
    assertThat(budgeted(CAT1)).isEqualTo(Zero)
  }

  @Test
  fun `Names targets that have passed`() = runRunnerTest {
    note(CAT1, "#template 500 by 2023-12\n#template 50")

    val outcome = runner.applyMonth(FEB, overwrite = false)

    assertThat(outcome)
      .isInstanceOf<Applied>()
      .prop(Applied::pastTargets)
      .isEqualTo(listOf(PastTarget("cat1", 500.0, YearMonth(2023, 12))))
  }

  private class RunnerTestScope(
    database: BudgetDatabase,
    private val driver: SqlDriver,
    private val syncDao: SyncDao,
  ) : BudgetSync {
    val syncCalls = mutableListOf<List<LocalChange>>()
    private val contexts = TestCoroutineContexts(EmptyCoroutineContext)
    val preferences = PreferencesDao(database, contexts)
    private val budgetDao = BudgetDao(database, contexts)
    private val categoryDao = CategoryDao(database)
    private val calendar = Calendar { TODAY }
    private val calculator = BudgetMonthCalculatorImpl(budgetDao, preferences, calendar, contexts)

    val runner =
      TemplateRunnerImpl(
        budgetSync = this,
        budgetDao = budgetDao,
        categoryDao = categoryDao,
        preferencesDao = preferences,
        calculator = calculator,
        calendar = calendar,
        formatPreferences = FakeBudgetFormatPreferences(),
        scheduleDao = ScheduleDao(database),
        rulesLoader =
          TransactionRulesLoaderImpl(RulesDao(database), RuleContextDao(database)) {
            "id"
          },
      )

    override suspend fun invoke(changes: List<LocalChange>) {
      syncCalls.add(changes)
      syncDao.sendMessages(changes)
    }

    override fun schedule() = Unit

    private suspend fun category(id: CategoryId): CategoryMonth =
      calculator.observe(FEB).first().categories.single { it.id == id }

    suspend fun budgeted(id: CategoryId): Amount = category(id).budgeted

    suspend fun goal(id: CategoryId): Goal? = category(id).goal

    suspend fun stored(id: CategoryId): List<Template>? =
      categoryDao.templateSources().single { it.id == id }.goal_def

    suspend fun note(id: CategoryId, note: String) =
      run("INSERT OR REPLACE INTO notes(id, note) VALUES ('${id.value}', '$note')")

    suspend fun transaction(
      id: String,
      date: Int,
      amount: Int,
      category: CategoryId = CAT1,
    ) =
      run(
        "INSERT INTO transactions(id, acct, category, amount, date, tombstone) " +
          "VALUES ('$id', 'account1', '${category.value}', $amount, $date, 0)",
      )

    suspend fun run(sql: String) {
      driver.execute(identifier = null, sql = sql, parameters = 0).await()
    }
  }

  private fun runRunnerTest(action: suspend RunnerTestScope.() -> Unit) = runTest {
    val driver = inMemoryDriverFactory().create(BudgetId("abc-123"), server = null)
    driver.use {
      val database = buildDatabase(driver)
      val scope = RunnerTestScope(database, driver, SyncDao(database, driver, Clock.System))
      SETUP.forEach { sql -> scope.run(sql) }
      scope.preferences[SyncedPrefKey.FeatureFlag.GoalTemplates] = "true"
      scope.action()
    }
  }

  private companion object {
    val TODAY = LocalDate(2024, 2, 15)
    val FEB = YearMonth(2024, 2)

    val CAT1 = CategoryId("cat1")
    val CAT2 = CategoryId("cat2")
    val CAT4 = CategoryId("cat4")
    val GROUP1 = CategoryGroupId("group1")

    @Suppress("MaxLineLength")
    val SETUP =
      listOf(
        "INSERT INTO category_groups(id, name, is_income, sort_order) VALUES ('income-group', 'Income', 1, 2)",
        "INSERT INTO category_groups(id, name, is_income, sort_order) VALUES ('group1', 'group1', 0, 1)",
        "INSERT INTO categories(id, name, is_income, cat_group, sort_order) VALUES ('income-cat', 'Income', 1, 'income-group', 1)",
        "INSERT INTO categories(id, name, is_income, cat_group, sort_order) VALUES ('cat1', 'cat1', 0, 'group1', 1)",
        "INSERT INTO categories(id, name, is_income, cat_group, sort_order) VALUES ('cat2', 'cat2', 0, 'group1', 2)",
        "INSERT INTO category_mapping(id, transferId) VALUES ('income-cat', 'income-cat'), ('cat1', 'cat1'), ('cat2', 'cat2')",
        "INSERT INTO accounts(id, name, offbudget) VALUES ('account1', 'Account 1', 0)",
      )
  }
}
