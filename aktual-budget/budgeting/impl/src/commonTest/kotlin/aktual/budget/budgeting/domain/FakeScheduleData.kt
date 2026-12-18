package aktual.budget.budgeting.domain

import aktual.budget.model.CategoryId
import aktual.budget.model.Template
import aktual.budget.rules.domain.RuleActions
import aktual.budget.rules.domain.RuleTransaction
import aktual.budget.rules.domain.SnapshotRuleContext
import kotlinx.datetime.LocalDate

// Answers each query the way the database would, from [transactions]
internal class FakeScheduleData(
  override var today: LocalDate = LocalDate(2017, 1, 1),
  val schedules: MutableList<TemplateSchedule> = mutableListOf(),
  val transactions: MutableList<ScheduleTransaction> = mutableListOf(),
) : ScheduleData {
  // The ranges asked for, start to end
  val categoryRanges = mutableListOf<Pair<LocalDate, LocalDate>>()
  val linkedRanges = mutableListOf<Pair<LocalDate, LocalDate>>()

  private val context =
    SnapshotRuleContext(emptyList(), emptyList(), emptyMap(), uuidGenerator = { "id" })

  override fun schedule(template: Template.Schedule): TemplateSchedule? = schedules.firstOrNull {
    it.id == template.scheduleId || it.name == template.name
  }

  override suspend fun categoryTransactions(
    category: CategoryId,
    start: LocalDate,
    end: LocalDate,
  ): List<ScheduleTransaction> {
    categoryRanges += start to end
    return transactions.filter { it.category == category && it.date >= start && it.date < end }
  }

  override suspend fun linkedTransactions(
    start: LocalDate,
    end: LocalDate,
  ): List<ScheduleTransaction> {
    linkedRanges += start to end
    return transactions.filter { it.schedule != null && it.date >= start && it.date < end }
  }

  override suspend fun runRule(
    schedule: TemplateSchedule,
    transaction: RuleTransaction,
  ): RuleTransaction? =
    RuleActions.compile(schedule.rule, schedule.actions)?.run(transaction, context)
}
