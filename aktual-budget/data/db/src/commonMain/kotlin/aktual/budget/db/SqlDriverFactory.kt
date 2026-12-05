package aktual.budget.db

import aktual.budget.model.BudgetId
import aktual.core.model.ServerUrl
import app.cash.sqldelight.db.SqlDriver

fun interface SqlDriverFactory {
  fun create(budgetId: BudgetId, server: ServerUrl?): SqlDriver
}
