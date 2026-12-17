package aktual.budget.budgeting.ui

import aktual.budget.model.Amount
import aktual.budget.model.GoalStatus
import aktual.core.l10n.Strings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// packages/desktop-client/src/components/budget/util.ts getGoalRingProgress(). Null without a ring:
// an overspent balance is already red, and a funded goal has nothing left to do
internal fun GoalStatus.ringPercent(balance: Amount): Int? = percent.takeUnless {
  isFunded || balance < Zero
}

@Composable
internal fun GoalStatus.stateLabel(ringPercent: Int?): String =
  when {
    isFunded -> Strings.budgetingGoalStateFunded
    ringPercent != null -> Strings.budgetingGoalStateProgress("$ringPercent%")
    else -> Strings.budgetingGoalStateUnderfunded
  }

// packages/desktop-client/src/components/budget/GoalProgressRing.tsx. Fills like a pie
@Composable
internal fun GoalProgressRing(percent: Int, color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(RingSize)) {
    val stroke = RingStroke.toPx()
    drawCircle(color = color, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
    drawArc(
      color = color,
      startAngle = -90f,
      sweepAngle = FULL_CIRCLE * percent / FULL_PERCENT,
      useCenter = true,
      topLeft = Offset(stroke / 2, stroke / 2),
      size = Size(size.width - stroke, size.height - stroke),
    )
  }
}

private val RingSize = 10.dp
private val RingStroke = 1.5.dp
private const val FULL_CIRCLE = 360f
private const val FULL_PERCENT = 100
