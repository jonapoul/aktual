package aktual.budget.budgeting.ui

import aktual.budget.model.Amount
import aktual.budget.model.Goal
import aktual.budget.model.status
import aktual.test.setPreviewContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class GoalProgressRingTest {
  @Test
  fun `Only drawn while there's more to fund`() {
    assertThat(ringPercent(budgeted = 100.0, balance = 40.0)).isEqualTo(66)
    assertThat(ringPercent(budgeted = 0.0, balance = 0.0)).isEqualTo(0)
    assertThat(ringPercent(budgeted = 150.0, balance = 0.0)).isNull()
    assertThat(ringPercent(budgeted = 200.0, balance = 90.0)).isNull()
    assertThat(ringPercent(budgeted = 100.0, balance = -20.0)).isNull()
  }

  @Test
  fun `Balances describe their progress`() {
    assertState("Underfunded, 66% of goal") {
      BalancePill(balance = Amount(40.0), carryover = false, goal = status(100.0, 40.0))
    }
    assertState("Underfunded") {
      BalancePill(balance = Amount(-20.0), carryover = false, goal = status(100.0, -20.0))
    }
    assertState("Funded, Rolls over") {
      BalancePill(balance = Amount(90.0), carryover = true, goal = status(150.0, 90.0))
    }
  }

  @Test
  fun `Received income counts towards a long-term goal`() =
    assertState("Underfunded, 60% of goal") {
      ReceivedAmount(
        category(
          name = "Side work",
          budgeted = 200.0,
          spent = 180.0,
          balance = 0.0,
          goal = Goal(Amount(300.0), isLongTerm = true),
        ),
      )
    }

  private fun ringPercent(budgeted: Double, balance: Double): Int? =
    status(budgeted, balance).ringPercent(Amount(balance))

  private fun status(budgeted: Double, balance: Double) =
    Goal(Amount(150.0), isLongTerm = false)
      .status(Amount(budgeted), Amount(balance), decimalPlaces = 2)

  private fun assertState(expected: String, content: @Composable () -> Unit) = runComposeUiTest {
    setPreviewContent(content = content)
    onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected))
      .assertExists()
  }
}
