package aktual.budget.schedules.vm.edit

import aktual.budget.model.AccountId
import aktual.budget.model.PayeeId
import aktual.budget.schedules.domain.PostedSchedule
import aktual.budget.schedules.domain.ScheduleStatus
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate

@Immutable
sealed interface EditScheduleState {
  data object Loading : EditScheduleState

  sealed interface Failure : EditScheduleState

  data object NotFound : Failure

  @JvmInline value class OtherFailure(val reason: String) : Failure

  data class Loaded(
    val form: ScheduleForm,
    val saved: ScheduleForm,
    val isNew: Boolean,
    val hasChanges: Boolean,
    val isWorking: Boolean,
    val status: ScheduleStatus?,
    val payeeName: String?,
    val accountName: String?,
    val payees: ImmutableList<NamedEntity<PayeeId>>,
    val accounts: ImmutableList<NamedEntity<AccountId>>,
    val upcomingDates: ImmutableList<LocalDate>,
    // The occurrence a posted transaction would pay. Null if there's nothing to post, like for a
    // new or completed schedule
    val nextDate: LocalDate?,
  ) : EditScheduleState {
    // Schedules without a payee or account are left out of the list, so both are required here
    val canSave: Boolean
      get() = !isWorking && form.payee != null && form.account != null && (isNew || hasChanges)

    // Posting uses the saved schedule, so any edits have to be saved first
    val canPost: Boolean
      get() = !isWorking && !hasChanges && nextDate != null
  }
}

@Immutable
sealed interface EditScheduleError {
  data class DuplicateName(val name: String) : EditScheduleError

  data class Saving(val reason: String) : EditScheduleError

  data class Deleting(val reason: String) : EditScheduleError
}

sealed interface EditScheduleEvent {
  data object Created : EditScheduleEvent

  data object Saved : EditScheduleEvent

  data object Deleted : EditScheduleEvent

  data class Posted(val name: String?, val posted: PostedSchedule) : EditScheduleEvent

  data class PostFailed(val name: String?) : EditScheduleEvent

  data class UnpostFailed(val name: String?) : EditScheduleEvent
}
