package aktual.budget.transactions.ui

import aktual.budget.model.Amount
import aktual.budget.model.evaluateKeypadInput
import aktual.budget.model.toSignedInputText
import aktual.budget.transactions.vm.ReconcileStart
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AmountField
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.EditorSheet
import aktual.core.ui.LocalTimeZone
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.formatted
import aktual.core.ui.formattedString
import aktual.core.ui.toggleSign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlin.time.Instant
import kotlinx.datetime.toLocalDateTime

// The bank balance to reconcile with, as upstream's AccountReconcileModal. It starts at the cleared
// balance, all selected so the first digit typed replaces it
@Composable
internal fun ReconcileSheet(
  start: ReconcileStart,
  onConfirm: (Amount) -> Unit,
  onDismiss: () -> Unit,
) {
  val initial = start.cleared.toSignedInputText()
  val state =
    rememberTextFieldState(initialText = initial, initialSelection = TextRange(0, initial.length))
  val amount = evaluateKeypadInput(state.text.toString())

  EditorSheet(
    title = Strings.transactionsReconcile,
    cancelText = Strings.commonCancel,
    confirmText = Strings.transactionsReconcileConfirm,
    canConfirm = amount != null,
    onDismiss = onDismiss,
    onConfirm = { amount?.let(onConfirm) },
  ) {
    ReconcileFields(start = start, state = state)
  }
}

@Composable
private fun ReconcileFields(start: ReconcileStart, state: TextFieldState) =
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(text = Strings.transactionsReconcileMessage, style = typography.bodyMedium)

    AmountField(
      modifier = Modifier.fillMaxWidth(),
      state = state,
      keypad = true,
      onToggleSign = state::toggleSign,
    )

    val lastSynced = start.lastSynced
    if (lastSynced != null) {
      Text(
        text = Strings.transactionsReconcileLastSynced(lastSynced.formattedString()),
        style = typography.bodySmall,
        color = colors.textSecondary,
      )
      AktualButton(
        modifier = Modifier.fillMaxWidth(),
        text = Strings.transactionsReconcileUseLastSynced,
        onClick = { state.setTextAndPlaceCursorAtEnd(lastSynced.toSignedInputText()) },
      )
    }

    Text(
      text = lastReconciledText(start.lastReconciled),
      style = typography.bodySmall,
      color = colors.textSecondary,
    )
  }

@Composable
private fun lastReconciledText(lastReconciled: Instant?): String {
  if (lastReconciled == null) return Strings.transactionsReconcileNever
  val date = lastReconciled.toLocalDateTime(LocalTimeZone.current).date
  return Strings.transactionsReconcileLastReconciled(date.formatted())
}

@Preview
@Composable
private fun PreviewReconcileFields(
  @PreviewParameter(ReconcileFieldsProvider::class) params: ColorParams<ReconcileStart>,
) =
  PreviewWithColorParams(params, isModal = true) {
    ReconcileFields(start = this, state = rememberTextFieldState(cleared.toSignedInputText()))
  }

private class ReconcileFieldsProvider :
  ColorParamsProvider<ReconcileStart>(
    "Never synced" to
      ReconcileStart(cleared = PREVIEW_BALANCE, lastSynced = null, lastReconciled = null),
    "Debt synced" to
      ReconcileStart(
        cleared = PREVIEW_DEBT,
        lastSynced = PREVIEW_SYNCED,
        lastReconciled = PREVIEW_RECONCILED,
      ),
  )

private val PREVIEW_DEBT = Amount(-123.45)
private val PREVIEW_SYNCED = Amount(-100.00)
private val PREVIEW_RECONCILED = Instant.parse("2026-09-21T10:00:00Z")
