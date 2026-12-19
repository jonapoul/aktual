package aktual.budget.accounts.vm

import aktual.budget.model.AccountId

sealed interface CreateAccountEvent {
  value class Created(val id: AccountId) : CreateAccountEvent
}
