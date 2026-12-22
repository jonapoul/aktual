package aktual.budget.transactions.ui.edit

import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.budget.model.parsePastedAmount
import aktual.budget.model.toInputText
import aktual.budget.model.toSignedInputText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.setTextAndSelectAll
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// Only one field is edited at a time, as upstream's SingleActiveEditForm has it
internal enum class EditField {
  Amount,
  Payee,
  Category,
  Account,
  Date,
  Notes,
  ScheduleLink,
  // Typing either of these balances works out the amount
  BalanceAfter,
  BalanceToday,
}

// A field of the transaction, or of one of its split's parts
internal data class ActiveField(val field: EditField, val part: TransactionId? = null)

// What's being edited, and the text typed for it if that's an amount. They're kept together so a
// key can't land on the amount that was being typed before
@Stable
internal class EditFieldState {
  var active by mutableStateOf<ActiveField?>(null)
    private set

  val amountText = TextFieldState()

  // The balance being typed to set the amount, if one is
  val balanceField: EditField?
    get() = active?.field?.takeIf { it == BalanceAfter || it == BalanceToday }

  // Including through a balance
  val isTypingAmount: Boolean
    get() = active?.field == EditField.Amount || balanceField != null

  // So the next digit typed replaces it
  val isAmountSelected: Boolean
    get() = amountText.text.isNotEmpty() && amountText.selection.length == amountText.text.length

  fun edit(field: EditField, part: TransactionId? = null) {
    active = ActiveField(field, part)
  }

  fun typeAmount(text: String, part: TransactionId? = null) {
    amountText.setTextAndPlaceCursorAtEnd(text)
    active = ActiveField(EditField.Amount, part)
  }

  // A tap on an amount selects it, as upstream's mobile amount input does
  fun selectAmount(text: String, part: TransactionId? = null) {
    amountText.setTextAndSelectAll(text)
    active = ActiveField(EditField.Amount, part)
  }

  // Pasted text replaces the amount. The total is unsigned, a part signed from its split's side
  fun pasteAmount(text: String, part: TransactionId? = null) {
    val amount = parsePastedAmount(text) ?: return
    typeAmount(if (part == null) amount.toInputText() else amount.toSignedInputText(), part)
  }

  // Balances are signed, unlike the total
  fun typeBalance(balance: Amount, field: EditField) {
    amountText.setTextAndPlaceCursorAtEnd(balance.toSignedInputText())
    active = ActiveField(field)
  }

  fun selectBalance(balance: Amount, field: EditField) {
    amountText.setTextAndSelectAll(balance.toSignedInputText())
    active = ActiveField(field)
  }

  fun pasteBalance(text: String, field: EditField) {
    parsePastedAmount(text)?.let { typeBalance(it, field) }
  }

  // Into whichever amount or balance is being typed
  fun paste(text: String) {
    val field = balanceField
    if (field == null) pasteAmount(text, active?.part) else pasteBalance(text, field)
  }

  fun close() {
    active = null
  }
}
