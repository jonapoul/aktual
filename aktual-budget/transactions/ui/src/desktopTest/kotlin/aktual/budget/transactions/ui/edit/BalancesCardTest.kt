package aktual.budget.transactions.ui.edit

import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.transactions.vm.Transaction
import aktual.budget.transactions.vm.edit.TransactionBalances
import aktual.budget.transactions.vm.edit.TransactionForm
import aktual.test.setPreviewContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.LocalDate

class BalancesCardTest {
  // Follows the amount as the view model does
  private var amount by mutableStateOf(Amount(50.0))
  private var later by mutableStateOf(Amount(200.0))

  @Test
  fun `Typing the balance today sets the amount`() = runComposeUiTest {
    setPreviewContent { Editor() }

    onNodeWithText("Balance today").performScrollTo().performClick()
    type("5310")

    assertThat(amount).isEqualTo(Amount(110.0))
    onNodeWithText("Sets income to").assertExists()
    onNodeWithText("Done").performClick()
    waitForIdle()
    onNodeWithText("Sets income to").assertDoesNotExist()
  }

  @Test
  fun `Typing the balance after leaves later transactions out`() = runComposeUiTest {
    setPreviewContent { Editor() }

    onNodeWithText("Balance after").performScrollTo().performClick()
    type("5310")

    assertThat(amount).isEqualTo(Amount(310.0))
  }

  @Test
  fun `A balance that has fallen makes the transaction an expense`() = runComposeUiTest {
    setPreviewContent { Editor() }

    onNodeWithText("Balance today").performScrollTo().performClick()
    type("5160")

    assertThat(amount).isEqualTo(Amount(-40.0))
    onNodeWithText("Sets expense to").assertExists()
  }

  @Test
  fun `A balance can be typed as a sum, or below zero`() = runComposeUiTest {
    setPreviewContent { Editor() }

    onNodeWithText("Balance today").performScrollTo().performClick()
    type("5250+60")
    assertThat(amount).isEqualTo(Amount(110.0))

    onNodeWithText("Balance after").performClick()
    type("20")
    onNodeWithText("±").performClick()
    waitForIdle()
    assertThat(amount).isEqualTo(Amount(-5020.0))
  }

  // A sync can change the account while its balance is being typed
  @Test
  fun `A balance that changes elsewhere is retyped, keeping the amount`() = runComposeUiTest {
    setPreviewContent { Editor() }
    onNodeWithText("Balance today").performScrollTo().performClick()
    waitForIdle()

    later = Amount(300.0)
    waitForIdle()

    assertThat(amount).isEqualTo(Amount(50.0))
    onNodeWithText("5350.00", substring = true).assertExists()
  }

  private fun ComposeUiTest.type(keys: String) {
    keys.forEach { key ->
      onNodeWithText(key.toString()).performSemanticsAction(SemanticsActions.OnClick)
    }
    waitForIdle()
  }

  @Composable
  private fun Editor() =
    EditTransactionScaffold(
      state = previewLoaded(TRANSACTION, form(amount, later)),
      error = null,
      onAction = { if (it is SetAmount) amount = it.amount },
    )

  private companion object {
    val TRANSACTION =
      Transaction(
        id = TransactionId("growth"),
        date = LocalDate(2026, 12, 1),
        account = "Pension",
        payee = "Growth",
        notes = "Monthly growth",
        category = null,
        amount = Amount(50.0),
        balance = Amount(5050.0),
        specialCategory = OffBudget,
      )

    fun form(amount: Amount, later: Amount): TransactionForm {
      val before = Amount(5000.0)
      val form = previewForm(TRANSACTION)
      return form.copy(
        draft = form.draft.copy(amount = amount),
        balances = TransactionBalances(before, before + amount, before + later + amount),
        amountChange = amount - TRANSACTION.amount,
      )
    }
  }
}
