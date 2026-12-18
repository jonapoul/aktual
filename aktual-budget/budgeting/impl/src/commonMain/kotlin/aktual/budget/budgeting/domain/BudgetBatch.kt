package aktual.budget.budgeting.domain

import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.dao.BudgetRow
import aktual.budget.db.dao.DatabaseTables.REFLECT_BUDGETS
import aktual.budget.db.dao.DatabaseTables.ZERO_BUDGETS
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryId
import aktual.budget.model.Goal
import aktual.budget.model.LocalChange
import aktual.budget.model.MessageValue
import aktual.budget.model.localChange
import aktual.budget.model.messageValue
import aktual.budget.utils.BudgetSync
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number

// Changes sent together, keeping the values they replace so one UndoToken reverts them all
internal class BudgetBatch(private val type: BudgetType, private val budgetDao: BudgetDao) {
  val changes = mutableListOf<LocalChange>()

  // The first value seen for each cell, since nothing is applied until the batch is sent
  private val previous = linkedMapOf<Triple<String, String, String>, LocalChange>()

  private val table =
    when (type) {
      Envelope -> ZERO_BUDGETS
      Tracking -> REFLECT_BUDGETS
    }

  fun change(change: LocalChange, previous: MessageValue) {
    changes += change
    this.previous.getOrPut(Triple(change.dataset, change.row, change.column)) {
      change.copy(value = previous)
    }
  }

  // setBudget()
  suspend fun set(month: YearMonth, category: CategoryId, amount: Amount) =
    upsert(month, category, column = "amount", amount.messageValue())

  // setGoal(), which writes both columns. Long-term goals are flagged with 1
  suspend fun setGoal(month: YearMonth, category: CategoryId, goal: Goal?) {
    upsert(month, category, column = "goal", goal?.amount.messageValue())
    val isLongTerm = if (goal?.isLongTerm == true) MessageValue.Number(1) else MessageValue.Null
    upsert(month, category, column = "long_goal", isLongTerm)
  }

  // As upstream, an existing row for the month and category is updated whatever its ID
  suspend fun upsert(month: YearMonth, category: CategoryId, column: String, value: MessageValue) {
    val existing = budgetDao.budgetRow(type, month, category)
    if (existing != null) {
      change(LocalChange(table, existing.id, column, value), previous = existing[column])
    } else {
      val id = "${month.dbMonth}-${category.value}"
      changes += localChange(table, id, "month", month.dbMonth)
      changes += localChange(table, id, "category", category.value)
      change(LocalChange(table, id, column, value), previous = default(column))
    }
  }

  // Returns what undoes the batch, or null if it changed nothing that can be undone
  suspend fun send(budgetSync: BudgetSync): UndoToken? {
    if (changes.isEmpty()) return null
    budgetSync(changes)
    return previous.values.toList().takeIf { it.isNotEmpty() }?.let(::UndoToken)
  }
}

internal fun Amount.messageValue(): MessageValue = MessageValue.Number(toLong())

private fun Amount?.messageValue(): MessageValue = this?.messageValue() ?: MessageValue.Null

private operator fun BudgetRow.get(column: String): MessageValue =
  when (column) {
    "amount" -> amount.messageValue()
    "carryover" -> carryover.messageValue()
    "goal" -> goal?.let(MessageValue::Number) ?: MessageValue.Null
    "long_goal" -> longGoal?.let(MessageValue::Number) ?: MessageValue.Null
    else -> error("Unknown budget column $column")
  }

// What a new row reads as, which an undo resets it to since sync can't delete it
private fun default(column: String): MessageValue =
  when (column) {
    "goal",
    "long_goal" -> MessageValue.Null
    else -> MessageValue.Number(0)
  }

private const val DB_MONTH_FACTOR = 100

// Stored as YYYYMM
internal val YearMonth.dbMonth: Long
  get() = year.toLong() * DB_MONTH_FACTOR + month.number

internal fun Long.toYearMonth(): YearMonth =
  YearMonth(year = (this / DB_MONTH_FACTOR).toInt(), month = (this % DB_MONTH_FACTOR).toInt())
