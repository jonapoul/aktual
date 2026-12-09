package aktual.budget.reports.vm

import aktual.budget.db.ReportTransactions
import aktual.budget.model.Condition
import aktual.budget.model.ConditionOp
import aktual.budget.model.Field
import aktual.budget.model.Operator
import aktual.budget.rules.domain.TransactionFilter
import aktual.budget.rules.domain.TransactionFilterCompiler

// The ageOfMoneyTransactions query run over transactions that matched a report's conditions.
// Filtered by account, transfers to an on-budget account outside the filter count as money in or
// out too, like upstream's buildTransferInclusionFilter() in
// packages/desktop-client/src/components/reports/spreadsheets/age-of-money-spreadsheet.ts
internal fun ageOfMoneyTransactions(
  rows: List<ReportTransactions>,
  conditions: List<Condition>?,
  op: ConditionOp?,
  compiler: TransactionFilterCompiler,
): List<AgeOfMoneyTransaction> {
  val counterparts = compiler.counterpartFilter(conditions.orEmpty(), op ?: And)
  return rows
    .asSequence()
    .filter { row ->
      row.off_budget == false && row.amount != 0L && row.countsTowardsAge(counterparts)
    }
    .sortedBy { it.date }
    .map { AgeOfMoneyTransaction(it.date, it.amount) }
    .toList()
}

private fun ReportTransactions.countsTowardsAge(counterparts: TransactionFilter?): Boolean {
  val counterpart = transfer_acct
  if (counterpart == null || transfer_off_budget == true) return true
  if (counterparts == null || transfer_off_budget == null) return false
  val row =
    toFilterRow()
      .copy(
        account = counterpart,
        accountName = transfer_account_name,
        offBudget = false,
        accountGroup = transfer_account_group,
        accountGroupName = transfer_account_group_name,
      )
  return !counterparts.matches(row)
}

// Matches counterpart accounts inside the filtered set. Null when there are no account or account
// group conditions, or one upstream can't invert, so on-budget transfers are left out as usual.
// Account groups ported from upstream's age-of-money-spreadsheet.ts (actualbudget/actual#9766)
private fun TransactionFilterCompiler.counterpartFilter(
  conditions: List<Condition>,
  op: ConditionOp,
): TransactionFilter? {
  val accountConditions = conditions.filter { it.customName == null && it.field in ACCOUNT_FIELDS }
  if (accountConditions.isEmpty() || accountConditions.any { it.operator !in INVERTIBLE }) {
    return null
  }
  return compile(accountConditions, op)
}

private val ACCOUNT_FIELDS = setOf<Field>(Account, AccountGroup)

private val INVERTIBLE =
  setOf<Operator>(Is, IsNot, OneOf, NotOneOf, OnBudget, OffBudget, Contains, DoesNotContain)
