package aktual.budget.schedules.vm.list

import aktual.budget.model.ScheduleSort
import aktual.budget.schedules.domain.Schedule
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable sealed interface ListSchedulesState

value object Loading : ListSchedulesState

@JvmInline value class Failure(val cause: String?) : ListSchedulesState

value object Empty : ListSchedulesState

value class Success(
  val schedules: ImmutableList<Schedule>,
  val sort: ScheduleSort,
  val query: String = "",
) : ListSchedulesState
