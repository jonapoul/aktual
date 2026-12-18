package aktual.budget.home.ui

import aktual.budget.home.vm.HomeCardType
import aktual.budget.model.AccountId
import aktual.budget.model.ScheduleId
import aktual.budget.model.TransactionId
import aktual.budget.model.WidgetId
import kotlinx.collections.immutable.ImmutableList

internal sealed interface HomeAction

@JvmInline internal value class OpenAccount(val id: AccountId) : HomeAction

@JvmInline internal value class NewTransaction(val account: AccountId) : HomeAction

internal value object OpenBankSync : HomeAction

internal value object AddAccount : HomeAction

@JvmInline internal value class OpenBankSyncSettings(val id: AccountId) : HomeAction

@JvmInline internal value class LinkBankAccount(val id: AccountId) : HomeAction

internal value object ReviewUncategorised : HomeAction

@JvmInline internal value class OpenSchedule(val id: ScheduleId) : HomeAction

internal value object OpenSchedules : HomeAction

@JvmInline internal value class OpenTransaction(val id: TransactionId) : HomeAction

internal value object OpenTransactions : HomeAction

internal value object Retry : HomeAction

@JvmInline internal value class OpenReport(val id: WidgetId) : HomeAction

@JvmInline internal value class PinReport(val id: WidgetId) : HomeAction

@JvmInline internal value class UnpinReport(val id: WidgetId) : HomeAction

internal value class ReplaceReport(val old: WidgetId, val new: WidgetId) : HomeAction

internal value class SwapCards(val card: HomeCardType, val other: HomeCardType) : HomeAction

@JvmInline internal value class ReorderCards(val cards: ImmutableList<HomeCardType>) : HomeAction
