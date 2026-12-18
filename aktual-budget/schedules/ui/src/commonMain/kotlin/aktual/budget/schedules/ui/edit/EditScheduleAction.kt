package aktual.budget.schedules.ui.edit

import aktual.budget.model.AccountId
import aktual.budget.model.PayeeId
import aktual.budget.schedules.vm.edit.ScheduleAmount
import aktual.budget.schedules.vm.edit.ScheduleAmountType
import aktual.budget.schedules.vm.edit.ScheduleDate
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface EditScheduleAction

internal value object NavigateBack : EditScheduleAction

internal value object SaveSchedule : EditScheduleAction

internal value object RevertSchedule : EditScheduleAction

internal value object DeleteSchedule : EditScheduleAction

internal value object DismissError : EditScheduleAction

@JvmInline internal value class ViewTransactions(val title: String) : EditScheduleAction

@JvmInline internal value class SetName(val name: String) : EditScheduleAction

@JvmInline internal value class SetPayee(val id: PayeeId) : EditScheduleAction

@JvmInline internal value class SetAccount(val id: AccountId) : EditScheduleAction

@JvmInline internal value class SetAmount(val amount: ScheduleAmount) : EditScheduleAction

@JvmInline internal value class SetDate(val date: ScheduleDate) : EditScheduleAction

@JvmInline internal value class SetPostsTransaction(val posts: Boolean) : EditScheduleAction

@JvmInline internal value class SetAmountType(val type: ScheduleAmountType) : EditScheduleAction

@JvmInline internal value class SetSkipWeekend(val skip: Boolean) : EditScheduleAction
