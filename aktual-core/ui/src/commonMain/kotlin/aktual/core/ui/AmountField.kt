package aktual.core.ui

import aktual.budget.model.Amount
import aktual.budget.model.evaluateAmountInput
import aktual.budget.model.evaluateKeypadInput
import aktual.budget.model.parsePastedAmount
import aktual.budget.model.toSignedInputText
import aktual.budget.model.trimTrailingOperators
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A large text field for typing an amount. With [arithmetic], a row of + − × ÷ keys sits beneath
 * it, since a decimal keyboard has none of them. Read the text with `parseAmountInput` or
 * `evaluateAmountInput`.
 *
 * With [keypad], it's a [KeypadAmount] typed on an [AmountKeypad] beneath it instead of the system
 * keyboard, and [arithmetic] and [onKeyboardAction] don't apply. Read its text with
 * `evaluateKeypadInput`. [onToggleSign] adds a ± key to the keypad.
 */
@Composable
fun AmountField(
  state: TextFieldState,
  modifier: Modifier = Modifier,
  label: String? = null,
  arithmetic: Boolean = false,
  keypad: Boolean = false,
  onToggleSign: (() -> Unit)? = null,
  onKeyboardAction: KeyboardActionHandler? = null,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(AmountFieldDS.spacing)) {
    if (label != null) {
      Text(text = label, style = typography.labelLarge)
    }

    if (keypad) {
      KeypadAmount(state = state)
      AmountKeypad(state = state, onDone = null, onToggleSign = onToggleSign)
      return@Column
    }

    val [symbolBefore, symbolAfter] = currencySymbols()
    val text = state.text.toString()
    val format = LocalNumberFormatConfig.current.format
    val result = if (text.isExpression()) evaluateAmountInput(text, format) else null
    // Blank is zero, so only text that's there can be wrong. An operator at the end is still
    // waiting for its number
    val isError =
      text.isNotBlank() && evaluateAmountInput(text.trimTrailingOperators(), format) == null

    AktualTextField(
      modifier = Modifier.fillMaxWidth(),
      state = state,
      placeholderText = ZERO_PLACEHOLDER,
      leadingIcon = symbolBefore?.let { { CurrencySymbol(it) } },
      trailingIcon =
        if (result != null || symbolAfter != null) {
          {
            Row(verticalAlignment = CenterVertically) {
              if (result != null) ResultText(result)
              if (symbolAfter != null) CurrencySymbol(symbolAfter)
            }
          }
        } else {
          null
        },
      isError = isError,
      singleLine = true,
      keyboardOptions =
        KeyboardOptions(
          keyboardType = Decimal,
          imeAction = if (onKeyboardAction != null) Done else Default,
        ),
      onKeyboardAction = onKeyboardAction,
      textStyle =
        typography.headlineSmall
          .copy(color = if (isError) colors.errorText else colors.text)
          .tabular(),
    )

    if (arithmetic) {
      OperatorKeys(onKey = state::insertOperator)
    }
  }
}

// The currency symbol to show before the amount, and the one to show after it
@Composable
@ReadOnlyComposable
private fun currencySymbols(): Pair<String?, String?> {
  val currency = LocalCurrencyConfig.current
  val symbol = currency.currency.symbol.takeIf { it.isNotEmpty() }
  return symbol?.takeIf { currency.position == BeforeAmount } to
    symbol?.takeIf { currency.position == AfterAmount }
}

/**
 * An amount typed on an [AmountKeypad], shaped like [AmountField]'s text field but read-only, so it
 * doesn't bring up the system keyboard. Tapping it selects the whole amount, so the next digit
 * replaces it, then calls [onClick]. With more than one on a screen sharing a keypad, only the one
 * it types into [isActive].
 */
@Composable
fun KeypadAmount(
  state: TextFieldState,
  modifier: Modifier = Modifier,
  label: String? = null,
  isActive: Boolean = true,
  onClick: () -> Unit = {},
) =
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(AmountFieldDS.spacing)) {
    if (label != null) {
      Text(text = label, style = typography.labelLarge)
    }
    KeypadAmountBox(state = state, isActive = isActive, onClick = onClick)
  }

@Composable
private fun KeypadAmountBox(state: TextFieldState, isActive: Boolean, onClick: () -> Unit) {
  val [symbolBefore, symbolAfter] = currencySymbols()
  val text = state.text.toString()
  val result = if (text.isExpression()) evaluateKeypadInput(text) else null
  val isError = evaluateKeypadInput(text) == null
  val isAllSelected = isActive && text.isNotEmpty() && state.selection.length == text.length
  val selectAll = {
    state.edit { selection = TextRange(0, length) }
    onClick()
  }
  val label = Strings.commonAmount
  val errorDescription = Strings.inputInvalid
  val fieldColors = colors.textField()
  val textStyle = typography.headlineSmall.tabular()

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = TEXT_FIELD_MIN_HEIGHT)
        .background(colors.fieldBackground(), TextFieldShape)
        .border(
          width = 1.dp,
          color = boxBorderColor(isError = isError, isActive = isActive),
          shape = TextFieldShape,
        )
        // Not clickable, which would take focus from the keypad and its hardware keys
        .pointerInput(state) { detectTapGestures { selectAll() } }
        .semantics(mergeDescendants = true) {
          onClick(label) {
            selectAll()
            true
          }
          if (isError) error(errorDescription)
        }
        .padding(vertical = AmountFieldDS.boxVerticalPadding),
    verticalAlignment = CenterVertically,
  ) {
    if (symbolBefore != null) CurrencySymbol(symbolBefore)
    Row(
      modifier =
        Modifier.weight(1f)
          .padding(start = if (symbolBefore == null) AmountFieldDS.slotPadding else 0.dp),
      verticalAlignment = CenterVertically,
    ) {
      Text(
        modifier =
          if (isAllSelected) {
            Modifier.background(fieldColors.textSelectionColors.backgroundColor)
          } else {
            Modifier
          },
        text = keypadDisplayText(text.ifEmpty { ZERO_PLACEHOLDER }),
        style = textStyle,
        color = boxTextColor(isEmpty = text.isEmpty(), isError = isError),
        maxLines = 1,
      )
      if (isActive && !isAllSelected) {
        Box(
          Modifier.padding(start = AmountFieldDS.cursorGap)
            .size(AmountFieldDS.cursorWidth, AmountFieldDS.cursorHeight)
            .background(if (isError) colors.errorText else colors.formInputText),
        )
      }
    }
    if (result != null) ResultText(result)
    if (symbolAfter != null) CurrencySymbol(symbolAfter)
    if (result == null && symbolAfter == null) Spacer(Modifier.width(AmountFieldDS.slotPadding))
  }
}

@Composable
@ReadOnlyComposable
private fun boxBorderColor(isError: Boolean, isActive: Boolean): Color =
  when {
    isError -> colors.error
    isActive -> colors.formInputBorderSelected
    else -> colors.formInputBorder
  }

@Composable
@ReadOnlyComposable
private fun boxTextColor(isEmpty: Boolean, isError: Boolean): Color =
  when {
    isEmpty -> colors.formInputTextPlaceholder
    isError -> colors.errorText
    else -> colors.text
  }

@Composable
private fun CurrencySymbol(symbol: String) =
  Text(
    modifier = Modifier.padding(horizontal = AmountFieldDS.slotPadding),
    text = symbol,
    style = typography.bodyLarge,
    color = colors.textTertiary,
  )

// What the typed arithmetic comes to
@Composable
private fun ResultText(result: Amount) =
  Text(
    modifier = Modifier.padding(horizontal = AmountFieldDS.slotPadding),
    text = "= ${result.formattedString()}",
    style = typography.bodyLarge.tabular(),
    color = colors.textTertiary,
    maxLines = 1,
  )

// A minus at the start is the amount's sign, not arithmetic
private fun String.isExpression(): Boolean = drop(1).any { it in OPERATOR_CHARS }

@Composable
private fun OperatorKeys(onKey: (String) -> Unit, modifier: Modifier = Modifier) {
  val haptics = LocalHapticFeedback.current
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(AmountFieldDS.keySpacing),
  ) {
    operatorKeys().fastForEach { [symbol, description] ->
      AktualButton(
        kind = Tonal,
        modifier = Modifier.weight(1f).semantics { contentDescription = description },
        text = symbol,
        fontSize = AmountFieldDS.keyFontSize,
        onClick = {
          haptics.performHapticFeedback(KeyboardTap)
          onKey(symbol)
        },
      )
    }
  }
}

@Composable
private fun operatorKeys(): List<Pair<String, String>> =
  listOf(
    "+" to Strings.inputAdd,
    "−" to Strings.inputSubtract,
    "×" to Strings.inputMultiply,
    "÷" to Strings.inputDivide,
  )

/**
 * A calculator keypad typing an amount into [state], for a screen that shows the amount itself in
 * place of a text field. Each row of keys ends in one of [AmountField]'s operator keys, and the
 * last row has = to work out the sum, a ± key when there's [onToggleSign], and a Done button when
 * there's [onDone]. It takes focus while shown, so a hardware keyboard types into it too, with its
 * copy, paste and select all shortcuts. While the whole amount is selected, a digit or point
 * replaces it. [onPaste] gets the clipboard's text, which by default replaces the amount.
 */
@Composable
fun AmountKeypad(
  state: TextFieldState,
  onDone: (() -> Unit)?,
  modifier: Modifier = Modifier,
  canFinish: Boolean = true,
  onToggleSign: (() -> Unit)? = null,
  onPaste: (String) -> Unit = state::pasteAmount,
) {
  val operators = operatorKeys()
  val haptics = LocalHapticFeedback.current
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

  Column(
    // Previewed, so Enter means Done even while one of the keys has focus from being clicked
    modifier =
      modifier
        .onPreviewKeyEvent { event ->
          when (val input = event.toKeypadInput()) {
            null -> return@onPreviewKeyEvent false
            is Append -> state.typeKey(input.text)
            Backspace -> state.backspace()
            Done -> {
              if (onDone == null) return@onPreviewKeyEvent false
              if (canFinish) onDone()
            }
            Evaluate -> state.evaluate()
            SelectAll -> state.edit { selection = TextRange(0, length) }
            Copy -> {
              val text = state.text.toString()
              if (text.isNotEmpty()) {
                scope.launch { clipboard.setClipEntry(plainTextClipEntry(text)) }
              }
            }
            Paste -> scope.launch { clipboard.getClipEntry()?.plainText()?.let(onPaste) }
          }
          true
        }
        .focusRequester(focusRequester)
        .focusable(),
    verticalArrangement = Arrangement.spacedBy(AmountFieldDS.keypadSpacing),
  ) {
    DIGIT_ROWS.fastForEachIndexed { index, digits ->
      KeypadRow {
        digits.fastForEach { digit -> KeypadKey(digit, onClick = { state.typeKey(digit) }) }
        OperatorKey(operators[index], state)
      }
    }

    KeypadRow {
      KeypadKey(
        text = LocalNumberFormatConfig.current.format.decimalSeparator,
        onClick = { state.typeKey(DECIMAL_POINT) },
      )
      KeypadKey(ZERO, onClick = { state.typeKey(ZERO) })
      BackspaceKey(state)
      OperatorKey(operators[DIGIT_ROWS.size], state)
    }

    KeypadRow {
      if (onToggleSign != null) {
        KeypadKey(SIGN, kind = Tonal, description = Strings.inputToggleSign, onClick = onToggleSign)
      }
      // Done takes the rest of the row, or = does when there's no Done
      val signKeys = if (onToggleSign != null) 1 else 0
      val equalsWeight = if (onDone != null) 1 else LAST_ROW_KEYS - signKeys
      KeypadKey(
        modifier = Modifier.weight(equalsWeight.toFloat()),
        text = EQUALS,
        kind = Tonal,
        description = Strings.inputEquals,
        onClick = { state.evaluate() },
      )
      if (onDone != null) {
        val doneWeight = LAST_ROW_KEYS - 1 - signKeys
        AktualButton(
          kind = Primary,
          modifier = Modifier.weight(doneWeight.toFloat()).height(keypadKeyHeight()),
          text = Strings.commonDone,
          isEnabled = canFinish,
          onClick = {
            haptics.performHapticFeedback(Confirm)
            onDone()
          },
        )
      }
    }
  }
}

/**
 * Text typed on [AmountKeypad], shown with the budget's decimal separator. The text itself always
 * uses a point, whichever key typed it.
 */
@Composable
@ReadOnlyComposable
fun keypadDisplayText(typed: String): String =
  typed.replace(DECIMAL_POINT, LocalNumberFormatConfig.current.format.decimalSeparator)

internal sealed interface KeypadInput {
  value class Append(val text: String) : KeypadInput

  value object Backspace : KeypadInput

  value object Done : KeypadInput

  value object Evaluate : KeypadInput

  value object SelectAll : KeypadInput

  value object Copy : KeypadInput

  value object Paste : KeypadInput
}

private fun KeyEvent.toKeypadInput(): KeypadInput? {
  if (type != KeyDown || isAltPressed) return null
  if (isCtrlPressed || isMetaPressed) return shortcutInput(key)
  return keypadInput(key, utf16CodePoint.toChar())
}

// Ctrl or Cmd with a key
internal fun shortcutInput(key: Key): KeypadInput? =
  when (key) {
    A -> SelectAll
    C -> Copy
    V -> Paste
    else -> null
  }

// A digit or point replaces the amount while it's all selected. Anything else carries on from the
// end of it
internal fun TextFieldState.typeKey(key: String) = edit {
  val isAllSelected = length > 0 && selection.length == length
  val isNumber = key.all { it.isDigit() || it == DECIMAL_POINT.single() }
  if (isAllSelected && isNumber) replace(0, length, key) else append(key)
  selection = TextRange(length)
}

// Typed at the cursor, or over the selection. While the whole amount is selected it carries on from
// the end, like the keypad
internal fun TextFieldState.insertOperator(symbol: String) = edit {
  val isAllSelected = length > 0 && selection.length == length
  val range = if (isAllSelected) TextRange(length) else selection
  replace(range.min, range.max, symbol)
  selection = TextRange(range.min + symbol.length)
}

/** Adds a minus to the start of the amount typed on the keypad, or takes it off */
fun TextFieldState.toggleSign() = edit {
  if (length > 0 && charAt(0) in MINUS_CHARS) replace(0, 1, "") else replace(0, 0, "-")
  selection = TextRange(length)
}

// Pasted text that reads as an amount replaces it
internal fun TextFieldState.pasteAmount(text: String) {
  parsePastedAmount(text)?.let { setTextAndPlaceCursorAtEnd(it.toSignedInputText()) }
}

// Swaps the sum for what it comes to. A sum with a typo in it is left alone
internal fun TextFieldState.evaluate() {
  val result = evaluateKeypadInput(text.toString()) ?: return
  setTextAndPlaceCursorAtEnd(result.toSignedInputText())
}

internal fun TextFieldState.backspace() = edit {
  if (length > 0) replace(length - 1, length, "")
  selection = TextRange(length)
}

// A hardware key as the keypad key it stands for, with operators typed as the keypad's symbols and
// a comma as its decimal point
internal fun keypadInput(key: Key, char: Char): KeypadInput? =
  when {
    key == Backspace -> Backspace
    key == Enter || key == NumPadEnter -> Done
    char == '=' -> Evaluate
    char in '0'..'9' -> KeypadInput.Append(char.toString())
    char == '.' || char == ',' -> KeypadInput.Append(DECIMAL_POINT)
    else -> HARDWARE_OPERATORS[char]?.let(KeypadInput::Append)
  }

@Composable
private fun RowScope.OperatorKey(operator: Pair<String, String>, state: TextFieldState) {
  val [symbol, description] = operator
  KeypadKey(symbol, kind = Tonal, description = description, onClick = { state.typeKey(symbol) })
}

@Composable
private inline fun KeypadRow(content: @Composable RowScope.() -> Unit) =
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(AmountFieldDS.keypadSpacing),
    content = content,
  )

// Held down, it keeps deleting until let go
@Composable
private fun RowScope.BackspaceKey(state: TextFieldState) {
  val haptics = LocalHapticFeedback.current
  val interactions = remember { MutableInteractionSource() }
  var hasRepeated by remember { mutableStateOf(false) }
  // The keypad can move on to another amount while this stays composed
  val latestState by rememberUpdatedState(state)

  LaunchedEffect(interactions) {
    var repeat: Job? = null
    interactions.interactions.collect { interaction ->
      when (interaction) {
        is PressInteraction.Press -> {
          // A hold that ended without a click, e.g. by dragging off the key, left this set
          hasRepeated = false
          repeat = launch {
            delay(AmountFieldDS.repeatDelay)
            while (latestState.text.isNotEmpty()) {
              hasRepeated = true
              haptics.performHapticFeedback(KeyboardTap)
              latestState.backspace()
              delay(AmountFieldDS.repeatInterval)
            }
          }
        }
        is PressInteraction.Release,
        is PressInteraction.Cancel -> repeat?.cancel()
      }
    }
  }

  KeypadKey(
    text = BACKSPACE,
    description = Strings.inputBackspace,
    interactionSource = interactions,
    onClick = {
      // Letting go after a hold isn't another press
      if (hasRepeated) hasRepeated = false else state.backspace()
    },
  )
}

@Composable
private fun RowScope.KeypadKey(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier.weight(1f),
  kind: ButtonKind = Normal,
  description: String? = null,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
  val haptics = LocalHapticFeedback.current
  AktualButton(
    kind = kind,
    interactionSource = interactionSource,
    modifier =
      modifier.height(keypadKeyHeight()).semantics {
        if (description != null) contentDescription = description
      },
    text = text,
    fontSize = AmountFieldDS.keyFontSize,
    onClick = {
      haptics.performHapticFeedback(KeyboardTap)
      onClick()
    },
  )
}

// Shorter on a short window, like a phone on its side, to leave room for the content above
@Composable
private fun keypadKeyHeight(): Dp =
  if (isCompactHeight()) AmountFieldDS.compactKeyHeight else AmountFieldDS.keyHeight

@Preview
@Composable
private fun PreviewAmountField(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    AmountField(
      modifier = Modifier.padding(8.dp),
      state = rememberTextFieldState(initialText = "120 + 35.50"),
      label = "Amount",
      arithmetic = true,
    )
  }

@Preview
@Composable
private fun PreviewKeypadAmountField(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    AmountField(
      modifier = Modifier.padding(8.dp),
      state = rememberTextFieldState(initialText = "120+35.50"),
      label = "Amount",
      keypad = true,
    )
  }

@Preview
@Composable
private fun PreviewSignedKeypadAmountField(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    AmountField(
      modifier = Modifier.padding(8.dp),
      state = rememberTextFieldState(initialText = "-42.10"),
      keypad = true,
      onToggleSign = {},
    )
  }

@Preview
@Composable
private fun PreviewAmountKeypad(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    AmountKeypad(
      modifier = Modifier.padding(8.dp),
      state = rememberTextFieldState(initialText = "42.10"),
      onDone = {},
    )
  }

private object AmountFieldDS {
  val spacing = 8.dp
  val keySpacing = 8.dp
  val keyFontSize = textSizes.extraLarge
  val keypadSpacing = 8.dp
  val keyHeight = 50.dp
  val compactKeyHeight = 40.dp
  val slotPadding = 12.dp
  val boxVerticalPadding = Dimens.Large
  val cursorGap = 2.dp
  val cursorWidth = 2.dp
  val cursorHeight = 24.dp
  val repeatDelay = 400.milliseconds
  val repeatInterval = 60.milliseconds
}

private const val ZERO_PLACEHOLDER = "0.00"
private const val DECIMAL_POINT = "."
private const val ZERO = "0"
private const val BACKSPACE = "⌫"
private const val EQUALS = "="
private const val SIGN = "±"
private const val LAST_ROW_KEYS = 4
private const val MINUS_CHARS = "-−"
private val HARDWARE_OPERATORS = mapOf('+' to "+", '-' to "−", '*' to "×", '/' to "÷")
private const val OPERATOR_CHARS = "+−×÷-*/"
private val DIGIT_ROWS = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
