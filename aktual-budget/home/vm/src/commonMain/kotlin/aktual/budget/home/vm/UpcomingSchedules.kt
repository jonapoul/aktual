package aktual.budget.home.vm

import aktual.budget.model.Amount
import aktual.budget.model.UpcomingLength
import aktual.budget.model.sumOf
import aktual.budget.schedules.domain.Schedule
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate

internal value class UpcomingSchedules(
  val length: UpcomingLength,
  val today: LocalDate,
  val schedules: ImmutableList<Schedule>,
) {
  val total: Amount
    get() = schedules.sumOf { it.amount }
}
