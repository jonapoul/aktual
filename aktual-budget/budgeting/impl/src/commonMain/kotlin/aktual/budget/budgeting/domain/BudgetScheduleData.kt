package aktual.budget.budgeting.domain

import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.schedules.GetAllActive
import aktual.budget.model.CategoryId
import aktual.budget.model.Field
import aktual.budget.model.Operator
import aktual.budget.model.Template
import aktual.budget.model.parseScheduleAmount
import aktual.budget.rules.domain.LoadedRules
import aktual.budget.rules.domain.RuleTransaction
import aktual.budget.rules.domain.TransactionRulesLoader
import aktual.budget.rules.domain.toDayOrNull
import aktual.budget.rules.domain.toRecurConfigOrNull
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// What schedule templates read from the budget database
internal class BudgetScheduleData(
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

// The schedule's date and amount from extractScheduleConds() in
// packages/loot-core/src/shared/schedules.ts. Null without a rule or a date
internal fun GetAllActive.toTemplateSchedule(): TemplateSchedule? {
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
