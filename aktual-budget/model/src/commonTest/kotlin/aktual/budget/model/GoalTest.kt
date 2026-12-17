package aktual.budget.model

import assertk.all
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test

class GoalTest {
  @Test
  fun `Monthly goals count the budgeted amount`() {
    assertThat(status(goal = 10_000, budgeted = 4_000, balance = 50_000)).all {
      prop(GoalStatus::funded).isEqualTo(Amount(4_000))
      prop(GoalStatus::difference).isEqualTo(Amount(-6_000))
      prop(GoalStatus::isFunded).isFalse()
      prop(GoalStatus::percent).isEqualTo(40)
    }
  }

  @Test
  fun `Long-term goals count the balance`() {
    val status = status(goal = 10_000, budgeted = 4_000, balance = 12_500, isLongTerm = true)
    assertThat(status).all {
      prop(GoalStatus::funded).isEqualTo(Amount(12_500))
      prop(GoalStatus::difference).isEqualTo(Amount(2_500))
      prop(GoalStatus::isFunded).isTrue()
      prop(GoalStatus::percent).isEqualTo(100)
    }
  }

  @Test
  fun `Progress rounds down until the goal is met`() {
    assertThat(status(goal = 100_000, budgeted = 99_999).percent).isEqualTo(99)
    assertThat(status(goal = 100_000, budgeted = 100_000).percent).isEqualTo(100)
  }

  @Test
  fun `Progress is never negative`() {
    val status = status(goal = 10_000, balance = -5_000, isLongTerm = true)
    assertThat(status.percent).isEqualTo(0)
  }

  @Test
  fun `A goal of zero is funded`() {
    assertThat(status(goal = 0, budgeted = 0)).all {
      prop(GoalStatus::isFunded).isTrue()
      prop(GoalStatus::percent).isEqualTo(100)
    }
  }

  @Test
  fun `Amounts compare as displayed`() {
    assertThat(status(goal = 10_020, budgeted = 10_000, decimalPlaces = 0).isFunded).isTrue()
    assertThat(status(goal = 10_020, budgeted = 10_000, decimalPlaces = 2).isFunded).isFalse()
  }

  private fun status(
    goal: Long,
    budgeted: Long = 0,
    balance: Long = 0,
    isLongTerm: Boolean = false,
    decimalPlaces: Int = 2,
  ) =
    Goal(Amount(goal), isLongTerm)
      .status(
        budgeted = Amount(budgeted),
        balance = Amount(balance),
        decimalPlaces = decimalPlaces,
      )
}
