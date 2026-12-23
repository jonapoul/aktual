package aktual.budget.schedules.vm.list

import aktual.budget.model.ScheduleSort
import aktual.budget.schedules.domain.Schedule
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList

@Immutable sealed interface ListSchedulesState

data object Loading : ListSchedulesState

@JvmInline value class Failure(val cause: String?) : ListSchedulesState

data object Empty : ListSchedulesState

data class Success(
  val schedules: ImmutableList<Schedule>,
  val sort: ScheduleSort,
  val query: String = "",
) : ListSchedulesState
