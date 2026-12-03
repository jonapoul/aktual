package aktual.budget.payees.ui

import aktual.budget.payees.vm.list.PayeeItem
import aktual.core.nav.EditRuleNavigator
import aktual.core.nav.ListRulesNavigator

// Like upstream's rule chip: create a rule for the payee when it has none, otherwise list them
internal fun openRules(
  payee: PayeeItem,
  editRule: EditRuleNavigator,
  listRules: ListRulesNavigator,
) {
  if (payee.numRules == 0) editRule(payee = payee.id) else listRules(payee = payee.id)
}
