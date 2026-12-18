package aktual.budget.budgeting.domain

import aktual.budget.db.BudgetCategories
import aktual.budget.db.dao.BudgetDao
import aktual.budget.db.dao.DatabaseTables.CATEGORIES
import aktual.budget.db.dao.DatabaseTables.NOTES
import aktual.budget.db.dao.DatabaseTables.ZERO_BUDGET_MONTHS
import aktual.budget.db.dao.MonthBudget
import aktual.budget.db.dao.NotesDao
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.CurrencyConfig
import aktual.budget.model.LocalChange
import aktual.budget.model.NumberFormatConfig
import aktual.budget.model.SyncedPrefKey
import aktual.budget.model.localChange
import aktual.budget.model.messageValue
import aktual.budget.utils.BudgetSync
import aktual.core.utils.Calendar
import aktual.di.BudgetScope
import aktual.prefs.BudgetFormatPreferences
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.format.char
import kotlinx.datetime.minus
import kotlinx.datetime.plus

@ContributesBinding(BudgetScope::class)
class BudgetWriterImpl
internal constructor(
  private val budgetSync: BudgetSync,
  private val budgetDao: BudgetDao,
  private val preferencesDao: PreferencesDao,
  private val calendar: Calendar,
  private val calculator: BudgetMonthCalculator,
  private val notesDao: NotesDao,
  private val formatPreferences: BudgetFormatPreferences,
) : BudgetWriter {
  private val averages = CategoryAverages(budgetDao, calendar)

  override suspend fun setBudget(month: YearMonth, category: CategoryId, amount: Amount) = send {
    set(month, category, amount)
  }

  override suspend fun undo(token: UndoToken) = budgetSync(token.changes)

  // SidebarCategory.tsx toggle-visibility
  override suspend fun setCategoryHidden(category: CategoryId, hidden: Boolean): UndoToken {
    budgetSync(localChange(CATEGORIES, category.value, "hidden", hidden))
    return UndoToken(listOf(localChange(CATEGORIES, category.value, "hidden", !hidden)))
  }

  // setCategoryCarryover()
  override suspend fun setCarryover(
    from: YearMonth,
    category: CategoryId,
    enabled: Boolean,
  ): UndoToken? {
    val end = bounds().endInclusive
    return send {
      for (month in from..end) {
        upsert(month, category, column = "carryover", enabled.messageValue())
      }
    }
  }

  // copySinglePreviousMonth()
  override suspend fun copySinglePreviousMonth(month: YearMonth, category: CategoryId): UndoToken? {
    val type = type()
    val previous = budgetDao.budgetsInMonth(type, month.previous())
    return send(type) { copyFrom(previous, month, category) }
  }

  // setNMonthAvg()
  override suspend fun setSingleAverage(
    month: YearMonth,
    category: CategoryId,
    months: Int,
  ): UndoToken? {
    val type = type()
    val isIncome = budgetDao.categories().firstOrNull { it.id == category }?.is_income == true
    val window = averageWindow(month, months)
    val average = average(type, window, spentIn(window), category, isIncome)
    return send(type) { set(month, category, average) }
  }

  // copyUntilYearEnd()
  override suspend fun copyUntilYearEnd(month: YearMonth, category: CategoryId): UndoToken? {
    val type = type()
    val current = budgetDao.budgetsInMonth(type, month)
    val end = yearEnd(month)
    return send(type) { copyToYearEnd(current, month, end, category) }
  }

  // Ported from upstream's packages/loot-core/src/server/budget/actions.ts copyGroupPreviousMonth()
  // (actualbudget/actual#9492)
  override suspend fun copyGroupPreviousMonth(
    month: YearMonth,
    group: CategoryGroupId,
  ): UndoToken? {
    val type = type()
    val categories = groupCategories(group).filter { type == Tracking || it.is_income != true }
    if (categories.isEmpty()) return null
    val previous = budgetDao.budgetsInMonth(type, month.previous())
    return send(type) { categories.forEach { copyFrom(previous, month, it.id) } }
  }

  // Ported from upstream's packages/loot-core/src/server/budget/actions.ts setGroupNMonthAvg()
  // (actualbudget/actual#9492)
  override suspend fun setGroupAverage(
    month: YearMonth,
    group: CategoryGroupId,
    months: Int,
  ): UndoToken? {
    val type = type()
    val categories = groupCategories(group).filter { type == Tracking || it.is_income != true }
    if (categories.isEmpty()) return null
    val window = averageWindow(month, months)
    val spent = spentIn(window)
    val averages = categories.associate {
      it.id to average(type, window, spent, it.id, it.is_income == true)
    }
    return send(type) { averages.forEach { [category, amount] -> set(month, category, amount) } }
  }

  // Ported from upstream's packages/loot-core/src/server/budget/actions.ts copyGroupUntilYearEnd()
  // (actualbudget/actual#9492). Unlike the others, income categories are copied in any budget
  override suspend fun copyGroupUntilYearEnd(
    month: YearMonth,
    group: CategoryGroupId,
  ): UndoToken? {
    val categories = groupCategories(group)
    if (categories.isEmpty()) return null
    val type = type()
    val current = budgetDao.budgetsInMonth(type, month)
    val end = yearEnd(month)
    return send(type) { categories.forEach { copyToYearEnd(current, month, end, it.id) } }
  }

  // getGroupCategories(): the group's visible categories, or none when the group is hidden
  private suspend fun groupCategories(group: CategoryGroupId): List<BudgetCategories> =
    budgetDao.categories().filter { it.group_id == group && !it.hidden && !it.group_hidden }

  // Upstream budgets zero when the category had no row last month
  private suspend fun BudgetBatch.copyFrom(
    previous: List<MonthBudget>,
    month: YearMonth,
    category: CategoryId,
  ) = set(month, category, previous.firstOrNull { it.category == category }?.amount ?: Zero)

  private suspend fun BudgetBatch.copyToYearEnd(
    current: List<MonthBudget>,
    month: YearMonth,
    end: YearMonth,
    category: CategoryId,
  ) {
    val amount = current.firstOrNull { it.category == category }?.amount ?: Zero
    for (future in month.next()..end) set(future, category, amount)
  }

  private suspend fun yearEnd(month: YearMonth): YearMonth =
    minOf(YearMonth(month.year, Month.DECEMBER), bounds().endInclusive)

  // copyPreviousMonth()
  override suspend fun copyPreviousMonth(month: YearMonth): UndoToken? {
    val type = type()
    val previous = budgetDao.budgetsInMonth(type, month.previous())
    return send(type) {
      previous
        .filter { type == Tracking || !it.isIncome }
        .filter { !it.isHidden && !it.isGroupHidden }
        .forEach { set(month, it.category, it.amount) }
    }
  }

  // setZero(). Unlike the others, upstream zeroes hidden categories too
  override suspend fun setZero(month: YearMonth): UndoToken? {
    val type = type()
    val categories = budgetDao.categories()
    return send(type) {
      categories
        .filter { type == Tracking || it.is_income != true }
        .forEach { set(month, it.id, Zero) }
    }
  }

  // set3MonthAvg(), set6MonthAvg() and set12MonthAvg()
  override suspend fun setAverage(month: YearMonth, months: Int): UndoToken? {
    val type = type()
    val categories =
      budgetDao
        .categories()
        .filter { !it.hidden && !it.group_hidden }
        .filter { type == Tracking || it.is_income != true }
    val window = averageWindow(month, months)
    val spent = spentIn(window)
    val averages = categories.associate {
      it.id to average(type, window, spent, it.id, it.is_income == true)
    }
    return send(type) { averages.forEach { [category, amount] -> set(month, category, amount) } }
  }

  // transferCategory()
  override suspend fun transferCategory(
    month: YearMonth,
    amount: Amount,
    from: CategoryId,
    to: CategoryId?,
  ): UndoToken? {
    val sheet = envelope(month) ?: return null
    return send(Envelope) {
      set(month, from, sheet.budgeted(from) - amount)
      if (to != null) set(month, to, sheet.budgeted(to) + amount)
      movementNote(sheet, amount, sheet.name(from), to?.let(sheet::name) ?: TO_BUDGET)
    }
  }

  // transferAvailable()
  override suspend fun transferAvailable(
    month: YearMonth,
    amount: Amount,
    category: CategoryId,
  ): UndoToken? {
    val sheet = envelope(month) ?: return null
    val clamped = maxOf(minOf(amount, sheet.toBudget), Zero)
    return send(Envelope) { set(month, category, sheet.budgeted(category) + clamped) }
  }

  // coverOverspending()
  override suspend fun coverOverspending(
    month: YearMonth,
    to: CategoryId,
    from: CategoryId?,
    amount: Amount?,
  ): UndoToken? {
    val sheet = envelope(month) ?: return null
    val available = if (from == null) sheet.toBudget else sheet.balance(from)
    val toCover = amount.orDefault(-sheet.balance(to))
    if (toCover <= Zero || available <= Zero) return null
    val cover = minOf(toCover, available)
    return send(Envelope) {
      if (from != null) set(month, from, sheet.budgeted(from) - cover)
      set(month, to, sheet.budgeted(to) + cover)
      movementNote(sheet, cover, from?.let(sheet::name) ?: TO_BUDGET, sheet.name(to))
    }
  }

  // coverOverbudgeted()
  override suspend fun coverOverbudgeted(
    month: YearMonth,
    category: CategoryId,
    amount: Amount?,
  ): UndoToken? {
    val sheet = envelope(month) ?: return null
    val available = sheet.balance(category)
    val toCover = amount.orDefault(-sheet.toBudget)
    if (toCover <= Zero || available <= Zero) return null
    val cover = minOf(toCover, available)
    return send(Envelope) {
      set(month, category, sheet.budgeted(category) - cover)
      movementNote(sheet, cover, sheet.name(category), OVERBUDGETED)
    }
  }

  // holdForNextMonth() and calcBufferedAmount()
  override suspend fun holdForNextMonth(month: YearMonth, amount: Amount): UndoToken? {
    val sheet = envelope(month) ?: return null
    if (sheet.toBudget <= Zero) return null
    // The stored amount, which isn't the sheet's when an income category is held instead
    val buffered = buffered(month)
    return send(Envelope) {
      setBuffer(month, buffered, buffered + minOf(maxOf(amount, -buffered), sheet.toBudget))
    }
  }

  // resetHold()
  override suspend fun resetHold(month: YearMonth): UndoToken? {
    val buffered = buffered(month)
    return send(Envelope) { setBuffer(month, buffered, Zero) }
  }

  private suspend fun buffered(month: YearMonth): Amount =
    budgetDao
      .observeEnvelopeMonths()
      .first()
      .firstOrNull { it.id.value == month.toString() }
      ?.buffered ?: Zero

  // setBuffer()
  private fun BudgetBatch.setBuffer(month: YearMonth, previous: Amount, amount: Amount) =
    change(
      LocalChange(ZERO_BUDGET_MONTHS, month.toString(), "buffered", amount.messageValue()),
      previous = previous.messageValue(),
    )

  private suspend fun envelope(month: YearMonth): BudgetMonth.Envelope? =
    calculator.observe(month).first() as? Envelope

  // addMovementNotes(). Not translated, since the note is synced
  private suspend fun BudgetBatch.movementNote(
    sheet: BudgetMonth.Envelope,
    amount: Amount,
    from: String,
    to: String,
  ) {
    val id = "budget-${sheet.month}"
    val stored = notesDao.getNote(id)
    val existing = stored.orEmpty()
    val displayAmount =
      amount.toString(
        numberFormatConfig =
          NumberFormatConfig(
            format = formatPreferences.numberFormat.get(),
            hideFraction = formatPreferences.hideFraction.get(),
          ),
        currencyConfig =
          CurrencyConfig(
            currency = formatPreferences.currency.get(),
            position = BeforeAmount,
            includeSpace = false,
          ),
        includeSign = false,
        isPrivacyEnabled = false,
        includeSymbol = false,
      )
    val day = NOTE_DAY_FORMAT.format(calendar.today())
    val note = "- Reassigned $displayAmount from $from → $to on $day"
    val text = if (existing.isEmpty()) note else "$existing\n$note"
    change(
      localChange(NOTES, id, "note", text),
      previous = stored.messageValue(),
    )
  }

  // Expense averages are flipped to a positive budget
  private suspend fun average(
    type: BudgetType,
    window: List<YearMonth>,
    spent: Map<MonthCategory, Long>,
    category: CategoryId,
    isIncome: Boolean,
  ): Amount {
    val average = averages.monthly(type, window, spent, category)
    return Amount(if (isIncome) average else -average)
  }

  private fun averageWindow(month: YearMonth, count: Int) = averages.window(month, count)

  private suspend fun spentIn(window: List<YearMonth>) = averages.spentIn(window)

  private suspend fun bounds(): ClosedRange<YearMonth> = calculator.observeBounds().first()

  // isTrackingBudget()
  private suspend fun type(): BudgetType =
    BudgetType.from(preferencesDao[SyncedPrefKey.Global.BudgetType]) ?: Envelope

  private suspend fun send(
    known: BudgetType? = null,
    block: suspend BudgetBatch.() -> Unit,
  ): UndoToken? {
    val batch = BudgetBatch(known ?: type(), budgetDao)
    batch.block()
    return batch.send(budgetSync)
  }
}

private const val TO_BUDGET = "To Budget"
private const val OVERBUDGETED = "Overbudgeted"

// MMMM dd
private val NOTE_DAY_FORMAT = LocalDate.Format {
  monthName(ENGLISH_FULL)
  char(' ')
  day()
}

// Upstream treats a zero amount as unset
private fun Amount?.orDefault(default: Amount): Amount = this?.takeIf { it != Zero } ?: default

// Upstream's budget-* and leftover-* cells, which are zero for unknown categories
private fun BudgetMonth.Envelope.budgeted(id: CategoryId): Amount =
  categories.firstOrNull { it.id == id }?.budgeted ?: Zero

private fun BudgetMonth.Envelope.balance(id: CategoryId): Amount =
  categories.firstOrNull { it.id == id }?.balance ?: Zero

private fun BudgetMonth.Envelope.name(id: CategoryId): String =
  categories.firstOrNull { it.id == id }?.name.orEmpty()

private fun YearMonth.previous(): YearMonth = minus(1, MONTH)

private fun YearMonth.next(): YearMonth = plus(1, MONTH)
