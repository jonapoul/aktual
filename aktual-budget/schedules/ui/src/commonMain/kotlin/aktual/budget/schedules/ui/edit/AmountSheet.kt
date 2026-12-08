package aktual.budget.schedules.ui.edit

import aktual.budget.model.Amount
import aktual.budget.model.evaluateKeypadInput
import aktual.budget.model.toInputText
import aktual.budget.schedules.vm.edit.ScheduleAmount
import aktual.budget.schedules.vm.edit.isDeposit
import aktual.budget.schedules.vm.edit.type
import aktual.budget.schedules.vm.edit.withDeposit
import aktual.core.l10n.Strings
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AmountKeypad
import aktual.core.ui.KeypadAmount
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun AmountSheet(
  amount: ScheduleAmount,
  onDismiss: () -> Unit,
  onConfirm: (ScheduleAmount) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isDeposit by remember { mutableStateOf(amount.isDeposit) }
  // The type is picked on the screen, so this only edits the values and whether it's paid or
  // received
  val type = amount.type
  val firstText = amount.first.toInputText()
  val secondText = amount.second()?.toInputText().orEmpty()
  val first =
    rememberTextFieldState(
      initialText = firstText,
      initialSelection = TextRange(0, firstText.length),
    )
  val second = rememberTextFieldState(initialText = secondText)
  // The keypad types into whichever amount was tapped last
  var active by remember { mutableStateOf(first) }

  // Typed amounts are unsigned, and pick up their sign from the payment/deposit toggle
  val firstAmount = evaluateKeypadInput(first.text.toString())
  val secondAmount = evaluateKeypadInput(second.text.toString())
  val result =
    when (type) {
      Exactly -> firstAmount?.let(ScheduleAmount::Exactly)
      Approximately -> firstAmount?.let(ScheduleAmount::Approximately)
      Between ->
        if (firstAmount != null && secondAmount != null) {
          ScheduleAmount.Between(firstAmount, secondAmount)
        } else {
          null
        }
    }?.withDeposit(isDeposit)

  // The sheet can't show a range that crosses zero, so an untouched amount is kept exactly as it
  // was
  val isUnchanged =
    isDeposit == amount.isDeposit &&
      first.text.toString() == firstText &&
      second.text.toString() == secondText

  EditorSheet(
    modifier = modifier,
    title = Strings.commonAmount,
    canConfirm = isUnchanged || result != null,
    onDismiss = onDismiss,
    onConfirm = { (if (isUnchanged) amount else result)?.let(onConfirm) },
  ) {
    AktualSlidingToggleButton(
      modifier = Modifier.fillMaxWidth(),
      selected = isDeposit,
      options = persistentListOf(false, true),
      onSelect = { isDeposit = it },
      string = { deposit ->
        if (deposit) Strings.commonDeposit else Strings.commonPayment
      },
    )

    if (type == Between) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(EditScheduleDS.fieldSpacing),
        verticalAlignment = CenterVertically,
      ) {
        for ((state, label) in
          listOf(first to Strings.editScheduleAmountFrom, second to Strings.editScheduleAmountTo)) {
          KeypadAmount(
            modifier = Modifier.weight(1f),
            state = state,
            label = label,
            isActive = state == active,
            onClick = { active = state },
          )
        }
      }
    } else {
      KeypadAmount(modifier = Modifier.fillMaxWidth(), state = first)
    }

    Text(
      text =
        when (type) {
          Exactly -> Strings.editScheduleAmountHintExactly
          Approximately -> Strings.editScheduleAmountHintApprox
          Between -> Strings.editScheduleAmountHintBetween
        },
      style = typography.bodySmall,
      color = colors.textTertiary,
    )

    AmountKeypad(state = if (type == Between) active else first, onDone = null)
  }
}

private val ScheduleAmount.first: Amount
  get() =
    when (this) {
      is Exactly -> amount
      is Approximately -> amount
      is Between -> minOf(from.abs(), to.abs())
    }

private fun ScheduleAmount.second(): Amount? =
  (this as? Between)?.let { maxOf(it.from.abs(), it.to.abs()) }

private fun Amount.abs(): Amount = if (this < Zero) -this else this
