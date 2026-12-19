package aktual.budget.model

import androidx.compose.runtime.Immutable
import kotlin.math.pow
import kotlin.math.round

// A category's goal for one month, as last worked out from its templates
@Immutable value class Goal(val amount: Amount, val isLongTerm: Boolean)

// How far a goal has been met. The difference is negative while underfunded
@Immutable
value class GoalStatus(val goal: Goal, val funded: Amount, val difference: Amount) {
  val isFunded: Boolean
    get() = difference >= Zero

  // Rounded down while underfunded, so it only reads 100 once the goal is met
  val percent: Int
    get() =
      when {
        isFunded -> MAX_PERCENT
        goal.amount <= Zero -> 0
        else ->
          (funded.toLong() * MAX_PERCENT / goal.amount.toLong())
            .toInt()
            .coerceIn(0, MAX_PERCENT - 1)
      }

  private companion object {
    const val MAX_PERCENT = 100
  }
}

// packages/desktop-client/src/components/budget/util.ts getGoalDifference(). Long-term goals count
// the whole balance, others what was budgeted this month. Amounts compare as they're displayed
fun Goal.status(budgeted: Amount, balance: Amount, decimalPlaces: Int): GoalStatus {
  val funded = if (isLongTerm) balance else budgeted
  return GoalStatus(
    goal = this,
    funded = funded,
    difference = funded.roundedTo(decimalPlaces) - amount.roundedTo(decimalPlaces),
  )
}

private const val STORED_DECIMALS = 2
private const val BASE = 10.0

private fun Amount.roundedTo(decimalPlaces: Int): Amount {
  if (decimalPlaces >= STORED_DECIMALS) return this
  val step = BASE.pow(STORED_DECIMALS - decimalPlaces)
  return Amount((round(toLong() / step) * step).toLong())
}
