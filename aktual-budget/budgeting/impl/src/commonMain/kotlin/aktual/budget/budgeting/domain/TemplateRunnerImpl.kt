package aktual.budget.budgeting.domain

import aktual.budget.budgeting.domain.TemplateResult.Computed
import aktual.budget.db.TemplateSources
import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.DatabaseTables.CATEGORIES
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.db.dao.ScheduleDao
import aktual.budget.db.schedules.GetAllActive
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Field
import aktual.budget.model.Operator
import aktual.budget.model.SyncedPrefKey
import aktual.budget.model.Template
import aktual.budget.model.TemplateJson
import aktual.budget.model.localChange
import aktual.budget.model.parseScheduleAmount
import aktual.budget.rules.domain.LoadedRules
import aktual.budget.rules.domain.RuleTransaction
import aktual.budget.rules.domain.TransactionRulesLoader
import aktual.budget.rules.domain.toDayOrNull
import aktual.budget.rules.domain.toRecurConfigOrNull
import aktual.budget.utils.BudgetSync
import aktual.core.utils.Calendar
import aktual.di.BudgetScope
import aktual.prefs.BudgetFormatPreferences
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

@ContributesBinding(BudgetScope::class)
class TemplateRunnerImpl
internal constructor(
  private val budgetSync: BudgetSync,
  private val budgetDao: BudgetDao,
  private val categoryDao: CategoryDao,
  private val preferencesDao: PreferencesDao,
  private val calculator: BudgetMonthCalculator,
  private val calendar: Calendar,
  private val formatPreferences: BudgetFormatPreferences,
  private val scheduleDao: ScheduleDao,
  private val rulesLoader: TransactionRulesLoader,
) : TemplateRunner {
  private val averages = CategoryAverages(budgetDao, calendar)

  override fun observeEnabled(): Flow<Boolean> =
    preferencesDao
      .observe(SyncedPrefKey.FeatureFlag.GoalTemplates)
      .map { it.toBoolean() }
      .distinctUntilChanged()

  // packages/loot-core/src/server/budget/app.ts checkTemplates()
  override suspend fun check(month: YearMonth): TemplateOutcome {
    val data = data(month, type())
    val templates = categoryDao.templateSources().associate { it.id to it.templates() }
    val errors =
      data.month.categories.mapNotNull { category ->
        val error = templates[category.id]?.findError(data.month, data.schedules)
        error?.let { CategoryError(category.name, it) }
      }
    return if (errors.isEmpty()) Passed else TemplateOutcome.Failed(errors)
  }

  override suspend fun applyMonth(month: YearMonth, overwrite: Boolean): TemplateOutcome =
    apply(month, overwrite, only = null)

  override suspend fun applyCategory(month: YearMonth, category: CategoryId): TemplateOutcome =
    apply(month, overwrite = true, only = setOf(category))

  override suspend fun applyGroup(month: YearMonth, group: CategoryGroupId): TemplateOutcome {
    val categories =
      budgetDao.categories().filter { it.group_id == group && !it.hidden && !it.group_hidden }
    return apply(month, overwrite = true, only = categories.mapTo(mutableSetOf()) { it.id })
  }

  // processTemplate(). Stored templates are refreshed from notes even when the run fails, as
  // upstream, but undoing only puts back the budgets and goals
  private suspend fun apply(
    month: YearMonth,
    overwrite: Boolean,
    only: Set<CategoryId>?,
  ): TemplateOutcome {
    val type = type()
    val data = data(month, type)
    val batch = BudgetBatch(type, budgetDao)
    val templates = batch.storeNoteTemplates(categoryDao.templateSources())

    return when (val result = computeTemplates(data, templates, overwrite, only)) {
      is Failed -> {
        batch.send(budgetSync)
        val names = data.month.categories.associate { it.id to it.name }
        TemplateOutcome.Failed(
          result.errors.map { [id, error] -> CategoryError(names[id].orEmpty(), error) },
        )
      }

      is Computed -> {
        batch.write(month, result)
        val token = batch.send(budgetSync)
        TemplateOutcome.Applied(result.budgets.size, token, result.pastTargets(data.month))
      }
    }
  }

  private suspend fun BudgetBatch.write(month: YearMonth, result: Computed) {
    for (budget in result.budgets) {
      set(month, budget.category, budget.budgeted)
      setGoal(month, budget.category, budget.goal)
    }
    for (category in result.clearedGoals) setGoal(month, category, goal = null)
  }

  // storeNoteTemplates() and resetCategoryGoalDefsWithNoTemplates(), only writing what changed.
  // Returns every category's templates
  private fun BudgetBatch.storeNoteTemplates(
    sources: List<TemplateSources>,
  ): Map<CategoryId, List<Template>> =
    sources
      .mapNotNull { source ->
        val templates = source.templates()
        if (!source.isAutomation && templates != source.goal_def.orEmpty()) {
          val json = templates.takeIf { it.isNotEmpty() }?.let(TemplateJson::encode)
          changes += localChange(CATEGORIES, source.id.value, "goal_def", json)
        }
        templates.takeIf { it.isNotEmpty() }?.let { source.id to it }
      }
      .toMap()

  private suspend fun data(month: YearMonth, type: BudgetType): TemplateData {
    val start = minOf(calculator.observeBounds().first().start, month)
    val months = calculator.observeRange(start..month).first()
    return BudgetTemplateData(
      months = months,
      type = type,
      currentMonth = calendar.today().yearMonth,
      hideFraction = formatPreferences.hideFraction.get(),
      averages = averages,
      schedules =
        BudgetScheduleData(
          schedules = scheduleDao.getAll().mapNotNull { it.toTemplateSchedule() },
          today = calendar.today(),
          budgetDao = budgetDao,
          rulesLoader = rulesLoader,
        ),
    )
  }

  private suspend fun type(): BudgetType =
    BudgetType.from(preferencesDao[SyncedPrefKey.Global.BudgetType]) ?: Envelope

  private class BudgetTemplateData(
    private val months: List<BudgetMonth>,
    private val type: BudgetType,
    override val currentMonth: YearMonth,
    override val hideFraction: Boolean,
    private val averages: CategoryAverages,
    override val schedules: ScheduleData,
  ) : TemplateData {
    override val month: BudgetMonth = months.last()

    // Every category's spending, fetched once per window length rather than once per category
    private val spentByWindow = mutableMapOf<Int, Map<MonthCategory, Long>>()

    override suspend fun month(month: YearMonth): BudgetMonth? = months.firstOrNull {
      it.month == month
    }

    override suspend fun monthlyAverage(category: CategoryId, months: Int): Double {
      val window = averages.window(month.month, months)
      val spent = spentByWindow.getOrPut(months) { averages.spentIn(window) }
      return averages.monthly(type, window, spent, category).toDouble()
    }

    override suspend fun weeklyAverage(category: CategoryId, weeks: Int): Double =
      averages.weekly(month.month, weeks, category)
  }

  private class BudgetScheduleData(
    private val schedules: List<TemplateSchedule>,
    override val today: LocalDate,
    private val budgetDao: BudgetDao,
    private val rulesLoader: TransactionRulesLoader,
  ) : ScheduleData {
    private var rules: LoadedRules? = null

    // Upstream prefers the ID, so renaming a schedule doesn't break automations
    override fun schedule(template: Template.Schedule): TemplateSchedule? {
      val id = template.scheduleId
      val name = template.name?.trim()
      return when {
        id != null -> schedules.firstOrNull { it.id == id }
        name != null -> schedules.firstOrNull { it.name?.trim() == name }
        else -> null
      }
    }

    override suspend fun categoryTransactions(
      category: CategoryId,
      start: LocalDate,
      end: LocalDate,
    ): List<ScheduleTransaction> =
      budgetDao.transactionsBetween(category, start, end).mapNotNull { row ->
        row.date?.let { ScheduleTransaction(it, row.schedule, row.amount?.toLong() ?: 0L) }
      }

    override suspend fun linkedTransactions(
      start: LocalDate,
      end: LocalDate,
    ): List<ScheduleTransaction> =
      budgetDao.scheduleTransactionsBetween(start, end).mapNotNull { row ->
        row.date?.let { ScheduleTransaction(it, row.schedule, category = row.category) }
      }

    override suspend fun runRule(
      schedule: TemplateSchedule,
      transaction: RuleTransaction,
    ): RuleTransaction? {
      val loaded = rules ?: rulesLoader.load().also { rules = it }
      return loaded.runActions(schedule.rule, schedule.actions, transaction)
    }
  }
}

// The schedule's date and amount from extractScheduleConds() in
// packages/loot-core/src/shared/schedules.ts. Null without a rule or a date
private fun GetAllActive.toTemplateSchedule(): TemplateSchedule? {
  val rule = rule ?: return null
  val conditions = _conditions.orEmpty()
  val dateValue =
    conditions.firstOrNull { it.field == Date && it.operator in DATE_OPERATORS }?.value
      ?: return null
  val date =
    dateValue.toRecurConfigOrNull()?.let(ScheduleDate::Recurring)
      ?: (dateValue as? JsonPrimitive)?.contentOrNull?.toDayOrNull()?.let(ScheduleDate::Once)
      ?: return null
  val amount = conditions.firstOrNull {
    it.field == Field.Amount && it.operator in AMOUNT_OPERATORS
  }
  return TemplateSchedule(
    id = id,
    name = name,
    rule = rule,
    isCompleted = completed == true,
    nextDate = next_date,
    date = date,
    amount = amount?.value?.toString()?.let(::parseScheduleAmount),
    actions = _actions.orEmpty(),
  )
}

private val DATE_OPERATORS = setOf<Operator>(Is, IsApprox)
private val AMOUNT_OPERATORS = setOf<Operator>(Is, IsApprox, IsBetween)

// Automations keep their stored templates, others are read from the note. An empty list is none
private fun TemplateSources.templates(): List<Template> =
  if (isAutomation) goal_def.orEmpty() else note?.let(::parseTemplateNote)?.templates.orEmpty()

private val TemplateSources.isAutomation: Boolean
  get() = template_settings?.get("source")?.jsonPrimitive?.contentOrNull == "ui"

// Only targets have a month that can pass
private fun Computed.pastTargets(month: BudgetMonth): List<PastTarget> {
  val names = month.categories.associate { it.id to it.name }
  return expired.flatMap { [id, templates] ->
    val name = names[id].orEmpty()
    templates.filterIsInstance<Template.By>().map { PastTarget(name, it.amount, it.month) } +
      templates.filterIsInstance<Template.Spend>().map { PastTarget(name, it.amount, it.month) }
  }
}
