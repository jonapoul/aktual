package aktual.budget.transactions.ui.edit

import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.transactions.domain.SplitPart
import aktual.budget.transactions.vm.Transaction
import aktual.budget.transactions.vm.edit.SplitPartForm
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Accounts
import aktual.test.readme.Demo.Categories
import aktual.test.readme.Demo.Payees
import aktual.test.readme.readmeScreenshot
import aktual.theme.MidnightColors
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

class ReadmeScreenshots {
  @Test
  fun editTransaction() =
    readmeScreenshot(
      "feature_edit_transaction",
      budgetName = Demo.BUDGET_NAME,
      colors = MidnightColors,
    ) {
      EditTransactionScaffold(state = previewLoaded(SPLIT, FORM), error = null, onAction = {})
    }

  private companion object {
    val SPLIT =
      Transaction(
        id = TransactionId("split"),
        date = Demo.Today,
        account = Accounts.BANK_OF_AMERICA,
        payee = Payees.HOME_DEPOT,
        notes = "#home-improvement",
        category = null,
        amount = Amount(-132.18),
        balance = Amount(4_317.24),
        split = Parent,
        children =
          persistentListOf(
            child("split-1", Categories.GENERAL, -92.20, notes = "Paint and brushes"),
            child("split-2", Categories.GIFT, -24.99, notes = "#birthday"),
            child("split-3", Categories.MEDICAL, -14.99, notes = "First aid kit"),
          ),
        totalChildren = 3,
      )

    val FORM =
      previewForm(SPLIT)
        .copy(
          parts =
            SPLIT.children
              .map { child ->
                SplitPartForm(
                  part = SplitPart(id = child.id, amount = child.amount, notes = child.notes),
                  payeeName = child.payee,
                  categoryName = child.category,
                )
              }
              .toImmutableList(),
          splitRemaining = SPLIT.splitRemaining,
        )

    fun child(id: String, category: String, amount: Double, notes: String? = null) =
      Transaction(
        id = TransactionId(id),
        date = Demo.Today,
        account = Accounts.BANK_OF_AMERICA,
        payee = Payees.HOME_DEPOT,
        notes = notes,
        category = category,
        amount = Amount(amount),
        balance = null,
        split = Child,
      )
  }
}
