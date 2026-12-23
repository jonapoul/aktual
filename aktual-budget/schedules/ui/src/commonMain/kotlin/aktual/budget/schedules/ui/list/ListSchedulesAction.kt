package aktual.budget.schedules.ui.list

import aktual.budget.model.ScheduleId
import aktual.budget.model.ScheduleSort
import aktual.budget.schedules.domain.Schedule
import kotlin.jvm.JvmInline

internal sealed interface ListSchedulesAction

internal data object Retry : ListSchedulesAction

internal data object CreateNew : ListSchedulesAction

@JvmInline internal value class Open(val id: ScheduleId) : ListSchedulesAction

internal data object OpenSearch : ListSchedulesAction

internal data object CloseSearch : ListSchedulesAction

@JvmInline internal value class SetQuery(val query: String) : ListSchedulesAction

@JvmInline internal value class Delete(val schedule: Schedule) : ListSchedulesAction

@JvmInline internal value class Post(val schedule: Schedule) : ListSchedulesAction

@JvmInline internal value class Complete(val schedule: Schedule) : ListSchedulesAction

@JvmInline internal value class Restart(val schedule: Schedule) : ListSchedulesAction

@JvmInline internal value class SetSort(val sort: ScheduleSort) : ListSchedulesAction

@JvmInline internal value class SetShowCompleted(val show: Boolean) : ListSchedulesAction
