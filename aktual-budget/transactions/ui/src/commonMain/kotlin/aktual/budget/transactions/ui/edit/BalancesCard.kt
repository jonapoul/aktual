package aktual.budget.transactions.ui.edit

import aktual.budget.model.Amount
import aktual.budget.model.evaluateKeypadInput
import aktual.budget.model.toSignedInputText
import aktual.budget.transactions.ui.color
import aktual.budget.transactions.vm.edit.TransactionBalances
import aktual.budget.transactions.vm.edit.TransactionForm
import aktual.core.icons.AktualIcons
import aktual.core.icons.Check
import aktual.core.icons.Copy
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.OnAction
import aktual.core.ui.formattedString
import aktual.core.ui.formattedText
import aktual.core.ui.keypadDisplayText
import aktual.core.ui.plainTextClipEntry
import aktual.core.ui.redacted
import aktual.core.ui.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.Center
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The account's balances around the transaction. Typing over one of the last two sets the amount
// to whatever gets the account there, e.g. to match what a pension's now worth
@Composable
internal fun BalancesCard(
  balances: TransactionBalances,
  form: TransactionForm,
  fieldState: EditFieldState,
  isIncome: Boolean,
) = DetailCard {
  BalanceBefore(balances.before, hasCopySpace = !fieldState.isTypingAmount)
  HorizontalDivider()
  EditableBalance(
    label = Strings.transactionBalanceAfter,
    copyLabel = Strings.transactionBalanceAfterCopy,
    balance = balances.after,
    field = BalanceAfter,
    form = form,
    fieldState = fieldState,
    isIncome = isIncome,
  )
  balances.today?.let { today ->
    HorizontalDivider()
    EditableBalance(
      label = Strings.transactionBalanceToday,
      copyLabel = Strings.transactionBalanceTodayCopy,
      balance = today,
      field = BalanceToday,
      form = form,
      fieldState = fieldState,
      isIncome = isIncome,
    )
  }
}

// It can't be changed, so its menu only copies it
@Composable
private fun BalanceBefore(balance: Amount, hasCopySpace: Boolean) {
  val menu = remember { AmountMenuState() }
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .amountClickable(
          menu = menu,
          label = Strings.commonCopy,
          onClick = { menu.isExpanded = true },
        )
        .heightIn(min = FieldRowHeight)
        .padding(horizontal = RowPadding),
    verticalAlignment = CenterVertically,
  ) {
    BalanceLabel(Strings.transactionBalanceBefore, Modifier.weight(1f))
    Box {
      Text(
        text = balance.formattedText(),
        fontSize = ValueSize,
        color = colors.textSecondary,
        style = LocalTextStyle.current.tabular(),
      )
      AmountMenu(menu, copyText = balance.toSignedInputText(), onPaste = null)
    }
    // Lines it up with the balances that have a copy button
    if (hasCopySpace) Spacer(Modifier.width(CopyButtonSize + CopyButtonGap - RowPadding))
  }
}

@Composable
private fun EditableBalance(
  label: String,
  copyLabel: String,
  balance: Amount,
  field: EditField,
  form: TransactionForm,
  fieldState: EditFieldState,
  isIncome: Boolean,
) {
  val isTyping = fieldState.balanceField == field
  val canCopy = !fieldState.isTypingAmount
  val menu = remember { AmountMenuState() }
  Row(verticalAlignment = CenterVertically) {
    Column(
      modifier =
        Modifier.weight(1f)
          .background(if (isTyping) colors.backgroundRaised else Color.Transparent)
          .amountClickable(
            menu = menu,
            label = label,
            onClick = { fieldState.selectBalance(balance, field) },
          )
          .padding(start = RowPadding, end = if (canCopy) CopyButtonGap else RowPadding),
    ) {
      Row(
        modifier = Modifier.heightIn(min = FieldRowHeight),
        verticalAlignment = CenterVertically,
      ) {
        BalanceLabel(
          text = label,
          modifier = Modifier.weight(1f),
          color = if (isTyping) colors.text else colors.textTertiary,
        )
        Box {
          BalanceValue(balance = balance, isTyping = isTyping, fieldState = fieldState)
          AmountMenu(
            menu = menu,
            copyText =
              if (isTyping) fieldState.amountText.text.toString() else balance.toSignedInputText(),
            onPaste = { fieldState.pasteBalance(it, field) },
          )
        }
      }
      if (isTyping) ResultingAmount(form = form, isIncome = isIncome)
    }
    if (canCopy) CopyBalanceButton(balance = balance, label = copyLabel)
  }
}

@Composable
private fun BalanceLabel(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = colors.textTertiary,
) = Text(modifier = modifier, text = text, fontSize = FieldLabelSize, color = color)

// Underlined like the amount, since it's typed the same way
@Composable
private fun BalanceValue(balance: Amount, isTyping: Boolean, fieldState: EditFieldState) {
  val typed = fieldState.amountText
  val isSelected = isTyping && fieldState.isAmountSelected
  val lineColor = if (isTyping) colors.accent else colors.formInputBorder
  val lineWidth = if (isTyping) UnderlineWidth else RestingUnderlineWidth
  Row(
    modifier =
      Modifier.drawBehind { underline(lineColor, lineWidth.toPx()) }.padding(bottom = 4.dp),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(CursorGap),
  ) {
    Text(
      modifier =
        Modifier.selectionHighlight(isSelected, LocalTextSelectionColors.current.backgroundColor),
      text =
        if (isTyping) {
          AnnotatedString(keypadDisplayText(typed.text.toString().ifEmpty { EMPTY_AMOUNT }))
        } else {
          balance.formattedText()
        },
      fontSize = ValueSize,
      fontWeight = SemiBold,
      color =
        when {
          !isTyping -> balance.color()
          typed.isValidAmount() -> colors.text
          else -> colors.errorText
        },
      style = LocalTextStyle.current.tabular(),
      maxLines = 1,
    )
    if (isTyping && !isSelected) {
      Box(modifier = Modifier.size(CursorWidth, CursorHeight).background(colors.accent))
    }
  }
}

// The amount up top is usually scrolled out of sight by the keypad
@Composable
private fun ResultingAmount(form: TransactionForm, isIncome: Boolean) =
  Row(
    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    val style = LocalTextStyle.current.tabular()
    val amount = form.draft.amount
    Text(
      modifier = Modifier.weight(1f),
      text =
        if (isIncome) {
          Strings.transactionBalanceSetsIncome
        } else {
          Strings.transactionBalanceSetsExpense
        },
      fontSize = FieldLabelSize,
      color = colors.textSecondary,
    )
    Text(
      text = amount.abs().formattedText(),
      fontSize = FieldLabelSize,
      fontWeight = SemiBold,
      color = if (isIncome) colors.numberPositive else colors.numberNegative,
      style = style,
    )
    val change = form.amountChange
    if (change != null && change != Zero) {
      Text(
        text = "(${change.formattedString(includeSign = true)})".redacted(),
        fontSize = FieldLabelSize,
        color = colors.textSecondary,
        style = style,
      )
    }
  }

// Shows a tick for a moment once it's copied
@Composable
private fun CopyBalanceButton(balance: Amount, label: String) {
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  var isCopied by remember { mutableStateOf(false) }
  LaunchedEffect(isCopied) {
    if (isCopied) {
      delay(COPIED_DURATION)
      isCopied = false
    }
  }
  Box(modifier = Modifier.size(CopyButtonSize), contentAlignment = Center) {
    AktualIconButton(
      imageVector = if (isCopied) AktualIcons.Check else AktualIcons.Copy,
      contentDescription = label,
      onClick = {
        scope.launch {
          clipboard.setClipEntry(plainTextClipEntry(balance.toSignedInputText()))
          isCopied = true
        }
      },
      size = CopyIconSize,
    )
  }
}

// Sends the amount that gets the account to each balance typed
@Composable
internal fun TypedBalanceEffect(
  form: TransactionForm,
  fieldState: EditFieldState,
  onAction: OnAction<EditTransactionAction>,
) {
  val latestForm by rememberUpdatedState(form)
  val latestOnAction by rememberUpdatedState(onAction)
  LaunchedEffect(fieldState) {
    snapshotFlow { fieldState.balanceField to fieldState.amountText.text.toString() }
      .collect { [field, text] ->
        val current = latestForm
        val balance = field?.let(current::balance) ?: return@collect
        val typed = evaluateKeypadInput(text) ?: return@collect
        latestOnAction(SetAmount(current.draft.amount + (typed - balance)))
      }
  }
}

// As RetypeAmountEffect, for a balance that changes some other way than by typing it. Stops typing
// one that's no longer shown
@Composable
internal fun RetypeBalanceEffect(form: TransactionForm, fieldState: EditFieldState) {
  val field = fieldState.balanceField ?: return
  val balance = form.balance(field)
  var previous by remember(field) { mutableStateOf(balance) }
  SideEffect(field, balance) {
    val before = previous
    previous = balance
    if (balance == null) {
      fieldState.close()
      return@SideEffect
    }
    if (balance == before) return@SideEffect
    val typed = evaluateKeypadInput(fieldState.amountText.text.toString())
    if (typed == before) fieldState.typeBalance(balance, field)
  }
}

// Null if the form doesn't show it
private fun TransactionForm.balance(field: EditField): Amount? =
  when {
    isSplit -> null
    field == BalanceAfter -> balances?.after
    field == BalanceToday -> balances?.today
    else -> null
  }

private val RowPadding = 16.dp
private val RestingUnderlineWidth = 1.dp
private val CursorHeight = 18.dp
private val CopyButtonSize = 48.dp
private val CopyButtonGap = 4.dp
private val CopyIconSize = 16.dp
private val COPIED_DURATION = 1.5.seconds
