package aktual.core.nav

import aktual.budget.model.AccountGroup
import aktual.budget.model.AccountId
import aktual.budget.model.CategoryId
import aktual.budget.model.ConditionsFilter
import aktual.budget.model.DashboardPageId
import aktual.budget.model.PayeeId
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.model.TagId
import aktual.budget.model.TransactionId
import aktual.budget.model.WidgetId
import kotlinx.datetime.YearMonth
import kotlinx.serialization.Serializable

// Routes with args must be data classes, not value classes. The nav stack is saved as JSON of the
// sealed BudgetNavKey type, and a value class serializes as its bare value with no type
// discriminator, so restoring it (e.g. after rotation) crashes

@Serializable value object HomeNavRoute : BudgetNavKey.Home

// Opened from the budget menu, so it goes on whichever tab is showing
@Serializable value object ApiKeysNavRoute : BudgetNavKey.Home

// Opened from the budget menu, so it goes on whichever tab is showing
@Serializable value object UserAccessNavRoute : BudgetNavKey.Home

// A null month shows the current one
@Serializable value class BudgetNavRoute(val month: YearMonth? = null) : BudgetNavKey.Budget

// One category's history, with its transactions in the selected month
@Serializable
value class BudgetCategoryNavRoute(val category: CategoryId, val month: YearMonth) :
  BudgetNavKey.Budget

// Dragging categories and groups into a new order on the budget page
@Serializable value object ReorderCategoriesNavRoute : BudgetNavKey.Budget

@Serializable value object TransactionsNavRoute : BudgetNavKey.Transactions

@Serializable value class TransactionsWithTagNavRoute(val id: TagId) : BudgetNavKey.Transactions

@Serializable value class AccountTransactionsNavRoute(val id: AccountId) : BudgetNavKey.Transactions

@Serializable value object CreateAccountNavRoute : BudgetNavKey.Transactions

@Serializable value object ManageAccountsNavRoute : BudgetNavKey.Transactions

@Serializable
value class AccountGroupTransactionsNavRoute(val group: AccountGroup) : BudgetNavKey.Transactions

@Serializable value object UncategorisedTransactionsNavRoute : BudgetNavKey.Transactions

@Serializable
value class CategoryTransactionsNavRoute(val category: CategoryId, val month: YearMonth) :
  BudgetNavKey.Transactions

// A report's group or interval, drilled down to
@Serializable
value class FilteredTransactionsNavRoute(val title: String, val filter: ConditionsFilter) :
  BudgetNavKey.Transactions

@Serializable
value class ScheduleTransactionsNavRoute(val title: String, val id: ScheduleId) :
  BudgetNavKey.Transactions

// The newest transactions a bank sync added, of total. Capped by the caller, since the IDs are
// saved with the nav stack
@Serializable
value class SyncedTransactionsNavRoute(val ids: List<TransactionId>, val total: Int) :
  BudgetNavKey.Transactions

@Serializable value class TransactionNavRoute(val id: TransactionId) : BudgetNavKey.Transactions

// Starts the new transaction in the account or category of the list it was added from
@Serializable
value class CreateTransactionNavRoute(
  val account: AccountId? = null,
  val category: CategoryId? = null,
) : BudgetNavKey.Transactions

@Serializable value object ReportsListNavRoute : BudgetNavKey.Reports

@Serializable value class ReportNavRoute(val id: WidgetId) : BudgetNavKey.Reports

@Serializable value class CreateReportNavRoute(val page: DashboardPageId) : BudgetNavKey.Reports

@Serializable value class NewCustomReportNavRoute(val page: DashboardPageId) : BudgetNavKey.Reports

// Filtered to the rules referring to payee, when set
@Serializable value class ListRulesNavRoute(val payee: PayeeId? = null) : BudgetNavKey.Rules

@Serializable value class EditRuleNavRoute(val id: RuleId) : BudgetNavKey.Rules

// Starts from `payee is X` and an empty `set category`, when payee is set
@Serializable value class CreateRuleNavRoute(val payee: PayeeId? = null) : BudgetNavKey.Rules

@Serializable value object ListSchedulesNavRoute : BudgetNavKey.Schedules

@Serializable value object CreateScheduleNavRoute : BudgetNavKey.Schedules

@Serializable value class EditScheduleNavRoute(val id: ScheduleId) : BudgetNavKey.Schedules

@Serializable value object ListTagsNavRoute : BudgetNavKey.Tags

@Serializable value object CreateTagNavRoute : BudgetNavKey.Tags

@Serializable value class EditTagNavRoute(val id: TagId) : BudgetNavKey.Tags

@Serializable value object ListPayeesNavRoute : BudgetNavKey.Payees

@Serializable value class EditPayeeNavRoute(val id: PayeeId) : BudgetNavKey.Payees

@Serializable value object ListPayeeLocationsNavRoute : BudgetNavKey.Payees

@Serializable value object SearchPayeeLocationsNavRoute : BudgetNavKey.Payees

@Serializable value object BankSyncNavRoute : BudgetNavKey.BankSync

@Serializable value class BankSyncSettingsNavRoute(val id: AccountId) : BudgetNavKey.BankSync

@Serializable value class LinkBankAccountNavRoute(val id: AccountId?) : BudgetNavKey.BankSync

@Serializable value object BankSyncProvidersNavRoute : BudgetNavKey.BankSync

@Serializable value class BankSyncProviderSetupNavRoute(val source: String) : BudgetNavKey.BankSync
