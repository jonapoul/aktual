package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.CategoryRow
import aktual.budget.model.Amount
import aktual.budget.model.Goal
import aktual.budget.model.GoalStatus
import aktual.budget.model.status
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.LocalCurrencyConfig
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.formattedString
import aktual.core.ui.redacted
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
@ReadOnlyComposable
internal fun Goal.status(budgeted: Amount, balance: Amount): GoalStatus =
  status(budgeted, balance, LocalCurrencyConfig.current.currency.decimalPlaces)

@Composable
@ReadOnlyComposable
internal fun CategoryRow.goalStatus(): GoalStatus? = goal?.status(budgeted, balance)

// Income counts what was received towards a long-term goal, as it has no balance of its own
@Composable
@ReadOnlyComposable
internal fun CategoryRow.receivedColor(): Color =
  goal?.status(budgeted, balance = spent)?.color()
    ?: if (spent > Zero) colors.numberPositive else colors.tableText

@Composable
@ReadOnlyComposable
internal fun GoalStatus.color(): Color =
  if (isFunded) colors.templateNumberFunded else colors.templateNumberUnderFunded

// Monthly goals only, up to what's left to budget. Long-term goals are saved for over time
internal fun GoalStatus.fundableFrom(toBudget: Amount?): Amount =
  if (toBudget == null || isFunded || goal.isLongTerm) {
    Zero
  } else {
    minOf(goal.amount - funded, toBudget)
  }

// packages/desktop-client/src/components/budget/GoalStatus.tsx
@Composable
internal fun GoalSection(status: GoalStatus, modifier: Modifier = Modifier) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Medium)) {
    Text(
      text = status.label().redacted(),
      fontSize = textSizes.medium,
      fontWeight = SemiBold,
      color = status.color(),
    )

    if (status.goal.amount > Zero) {
      val label = Strings.budgetingGoalProgress
      LinearProgressIndicator(
        progress = { status.percent / PERCENT },
        modifier =
          Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).semantics {
            contentDescription = label
          },
        color = status.color(),
        trackColor = colors.tableBorder,
        gapSize = 0.dp,
        drawStopIndicator = {},
      )
    }

    SummaryRow(
      label = if (status.goal.isLongTerm) Strings.budgetingGoalLongTerm else Strings.budgetingGoal,
      amount = status.goal.amount,
    )
    SummaryRow(
      label = if (status.goal.isLongTerm) Strings.commonBalance else Strings.commonBudgeted,
      amount = status.funded,
    )
  }
}

@Composable
private fun GoalStatus.label(): String =
  when {
    difference == Zero -> Strings.budgetingGoalFunded
    isFunded -> Strings.budgetingGoalOverfunded(difference.formattedString())
    else -> Strings.budgetingGoalUnderfunded((-difference).formattedString())
  }

private const val PERCENT = 100f

private class GoalCategoryProvider :
  ColorParamsProvider<CategoryRow>(
    goalCategory(goal = 150.0, budgeted = 100.0, balance = 40.0),
    goalCategory(goal = 150.0, budgeted = 0.0, balance = 0.0),
    goalCategory(goal = 100.0, budgeted = 100.0, balance = 0.0),
    goalCategory(goal = 100.0, budgeted = 120.0, balance = 60.0),
    goalCategory(goal = 150.0, budgeted = 100.0, balance = -20.0),
    goalCategory(goal = 1_000.0, budgeted = 50.0, balance = 900.0, isLongTerm = true),
  )

private fun goalCategory(
  goal: Double,
  budgeted: Double,
  balance: Double,
  isLongTerm: Boolean = false,
) =
  category(
    name = "Utilities",
    budgeted = budgeted,
    spent = 0.0,
    balance = balance,
    goal = Goal(Amount(goal), isLongTerm),
  )

// With the pill from the category's row
@Preview(widthDp = 360)
@Composable
private fun PreviewGoalSection(
  @PreviewParameter(GoalCategoryProvider::class) params: ColorParams<CategoryRow>,
) =
  PreviewWithColorParams(params, isModal = true) {
    val status = checkNotNull(goalStatus())
    Column(
      modifier = Modifier.padding(Dimens.Large),
      verticalArrangement = Arrangement.spacedBy(Dimens.Large),
    ) {
      BalancePill(balance = balance, carryover = carryover, goal = status)
      GoalSection(status = status)
    }
  }
