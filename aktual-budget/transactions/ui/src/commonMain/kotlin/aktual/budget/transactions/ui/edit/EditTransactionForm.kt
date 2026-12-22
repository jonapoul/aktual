package aktual.budget.transactions.ui.edit

import aktual.budget.model.Amount
import aktual.budget.model.evaluateKeypadInput
import aktual.budget.model.toInputText
import aktual.budget.model.toSignedInputText
import aktual.budget.tags.domain.TagLabel
import aktual.budget.transactions.domain.TransactionFields
import aktual.budget.transactions.vm.edit.ChangedElsewhere
import aktual.budget.transactions.vm.edit.LocationAction
import aktual.budget.transactions.vm.edit.TransactionForm
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.icons.Location
import aktual.core.icons.Split
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ButtonShape
import aktual.core.ui.DockedKeypad
import aktual.core.ui.FabClearance
import aktual.core.ui.OnAction
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.SlidingToggleItemPadding
import aktual.core.ui.WarningBanner
import aktual.core.ui.formatted
import aktual.core.ui.formattedText
import aktual.core.ui.keypadDisplayText
import aktual.core.ui.limitContentWidth
import aktual.core.ui.stringLong
import aktual.core.ui.switch
import aktual.core.ui.tabular
import aktual.core.ui.toggleSign
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.collectLatest

// Keeps the rows from stretching across a wide window
private fun Modifier.centredForm(): Modifier =
  this.limitContentWidth().padding(horizontal = CardInset)

internal fun TextFieldState.isValidAmount(): Boolean = evaluateKeypadInput(text.toString()) != null

@Composable
private fun ChangedElsewhereBanner(change: ChangedElsewhere) =
  WarningBanner(
    text =
      when (change) {
        Conflicting -> Strings.transactionChangedElsewhere
        Deleted -> Strings.transactionDeletedElsewhere
      },
  )

// The amount up top, typed with the docked keypad, then a card of rows that each open a picker. A
// saved transaction opens straight into this, so anything on it can be changed in place. A split
// lists its parts under them, with amounts of their own
@Composable
@Suppress("LongMethod")
internal fun EditTransactionForm(
  form: TransactionForm,
  fieldState: EditFieldState,
  onUnlock: () -> Unit,
  onAction: OnAction<EditTransactionAction>,
  scrollState: ScrollState,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
  changedElsewhere: ChangedElsewhere? = null,
) {
  val draft = form.draft
  val amountText = fieldState.amountText
  val isTyping = fieldState.isTypingAmount
  val isTypingTotal = fieldState.active == ActiveField(EditField.Amount)
  val isTypingBalance = fieldState.balanceField != null

  // Typed amounts are unsigned, and pick up their sign from the expense/income toggle. Zero has no
  // sign of its own, so the toggle is remembered for it
  var zeroIsIncome by remember { mutableStateOf(false) }
  val isIncome = if (draft.amount == Zero) zeroIsIncome else draft.amount > Zero

  TypedAmountEffect(fieldState = fieldState, isIncome = isIncome, onAction = onAction)
  RetypeAmountEffect(form = form, fieldState = fieldState, isIncome = isIncome)
  TypedBalanceEffect(form = form, fieldState = fieldState, onAction = onAction)
  RetypeBalanceEffect(form = form, fieldState = fieldState)
  if (isTypingTotal || isTypingBalance) {
    DisposableEffect(Unit) { onDispose { onAction(CommitAmount) } }
  }

  var keypadHeight by remember { mutableStateOf(0.dp) }
  if (isTypingBalance) ScrollToEndEffect(scrollState)
  val typeTotal = { fieldState.selectAmount(draft.amount.toInputText()) }

  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScrollWithBar(scrollState, contentPadding)
          .padding(contentPadding)
          .centredForm(),
      verticalArrangement = Arrangement.spacedBy(CardSpacing),
    ) {
      changedElsewhere?.let { ChangedElsewhereBanner(it) }

      if (form.isSplit) {
        SplitTotal(
          amount = draft.amount,
          typed = amountText.text.toString(),
          isTyping = isTypingTotal,
          isSelected = fieldState.isAmountSelected,
          isIncome = isIncome,
          isValid = amountText.isValidAmount(),
          onClick = typeTotal,
          onPaste = fieldState::pasteAmount,
        )

        SplitFieldsCard(form = form, onEdit = { fieldState.edit(it) })

        SplitParts(form = form, fieldState = fieldState, isIncome = isIncome, onAction = onAction)

        DetailCard {
          ScheduleRow(form = form, onClick = { fieldState.edit(ScheduleLink) })
          HorizontalDivider()
          NotesRow(
            notes = draft.notes,
            tags = form.options.tags,
            onClick = { fieldState.edit(Notes) },
          )
          HorizontalDivider()
          StatusRow(draft = draft, onUnlock = onUnlock, onAction = onAction)
        }
      } else {
        SignedAmount(
          amount = draft.amount,
          typed = amountText.text.toString(),
          isTyping = isTypingTotal,
          isSelected = fieldState.isAmountSelected,
          isIncome = isIncome,
          isValid = amountText.isValidAmount(),
          onClick = typeTotal,
          onPaste = fieldState::pasteAmount,
          onSign = { income ->
            zeroIsIncome = income
            onAction(SetAmount(draft.amount.signed(income)))
          },
        )

        FieldsCard(
          form = form,
          onEdit = { fieldState.edit(it) },
          onUnlock = onUnlock,
          onAction = onAction,
        )

        // As upstream's mobile editor, which only splits a transaction that has an amount
        if (draft.amount != Zero) {
          AktualButton(
            kind = Bare,
            modifier = Modifier.align(CenterHorizontally),
            text = Strings.transactionsSplit,
            icon = AktualIcons.Split,
            onClick = { onAction(SplitTransaction) },
          )
        }

        form.balances?.let { balances ->
          BalancesCard(
            balances = balances,
            form = form,
            fieldState = fieldState,
            isIncome = isIncome,
          )
        }
      }

      // Leaves room to scroll the fields clear of the keypad, or of the FABs
      if (isTyping) {
        Spacer(Modifier.height(keypadHeight))
      } else {
        Spacer(Modifier.height(FabClearance))
        BottomSpacing()
      }
    }

    DockedKeypad(
      isVisible = isTyping,
      state = amountText,
      canFinish = amountText.isValidAmount(),
      onDone = { fieldState.close() },
      onToggleSign = if (isTypingBalance) amountText::toggleSign else null,
      onPaste = fieldState::paste,
      onHeightChange = { keypadHeight = it },
    )
  }
}

// The balances are the last thing in the form, so this keeps them just above the keypad
@Composable
private fun ScrollToEndEffect(scrollState: ScrollState) =
  LaunchedEffect(scrollState) {
    snapshotFlow { scrollState.maxValue }.collectLatest { scrollState.animateScrollTo(it) }
  }

// Sends each amount typed to whichever amount is being edited, the transaction's or a part's
@Composable
private fun TypedAmountEffect(
  fieldState: EditFieldState,
  isIncome: Boolean,
  onAction: OnAction<EditTransactionAction>,
) {
  val latestIsIncome by rememberUpdatedState(isIncome)
  val latestOnAction by rememberUpdatedState(onAction)
  LaunchedEffect(fieldState) {
    snapshotFlow { fieldState.active to fieldState.amountText.text.toString() }
      .collect { [active, text] ->
        if (active?.field != EditField.Amount) return@collect
        val amount = evaluateKeypadInput(text) ?: return@collect
        val part = active.part
        if (part == null) {
          latestOnAction(SetAmount(amount.signed(latestIsIncome)))
        } else {
          latestOnAction(SetPartAmount(part, amount.negatedIf(!latestIsIncome)))
        }
      }
  }
}

// When the amount being typed changes in the draft some other way, e.g. by a sync, the text
// follows it, so the next key doesn't write the old amount back. Text that had already moved on
// from the old amount is being typed, so it's left alone
@Composable
private fun RetypeAmountEffect(
  form: TransactionForm,
  fieldState: EditFieldState,
  isIncome: Boolean,
) {
  val active = fieldState.active?.takeIf { it.field == EditField.Amount } ?: return
  val part = active.part
  val amount =
    if (part == null) form.draft.amount else form.parts.find { it.part.id == part }?.part?.amount
  var previous by remember(active) { mutableStateOf(amount) }
  SideEffect(active, amount) {
    val before = previous
    previous = amount
    if (amount == null || before == null || amount == before) return@SideEffect
    val typed = evaluateKeypadInput(fieldState.amountText.text.toString()) ?: return@SideEffect
    if (part == null) {
      // The total is typed unsigned
      if (typed == before.abs() && typed != amount.abs()) {
        fieldState.typeAmount(amount.toInputText())
      }
    } else if (typed.negatedIf(!isIncome) == before) {
      fieldState.typeAmount(amount.negatedIf(!isIncome).toSignedInputText(), part)
    }
  }
}

// The expense/income toggle over the amount
@Composable
private fun SignedAmount(
  amount: Amount,
  typed: String,
  isTyping: Boolean,
  isSelected: Boolean,
  isIncome: Boolean,
  isValid: Boolean,
  onClick: () -> Unit,
  onPaste: (String) -> Unit,
  onSign: (Boolean) -> Unit,
) =
  Column(
    modifier = Modifier.fillMaxWidth().padding(AmountPadding),
    horizontalAlignment = CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(AmountSpacing),
  ) {
    AktualSlidingToggleButton(
      modifier = Modifier.width(ToggleWidth),
      selected = isIncome,
      options = persistentListOf(false, true),
      onSelect = onSign,
      string = { income -> if (income) Strings.commonIncome else Strings.commonExpense },
      fontSize = ToggleTextSize,
    )

    HeroAmount(
      amount = amount,
      typed = typed,
      isTyping = isTyping,
      isSelected = isSelected,
      isIncome = isIncome,
      isValid = isValid,
      onClick = onClick,
      onPaste = onPaste,
    )
  }

@Composable
private fun FieldsCard(
  form: TransactionForm,
  onEdit: (EditField) -> Unit,
  onUnlock: () -> Unit,
  onAction: OnAction<EditTransactionAction>,
) {
  val draft = form.draft
  DetailCard {
    FieldRow(
      label = Strings.commonPayee,
      value = form.payeeName,
      onClick = { onEdit(Payee) },
      trailingContent =
        form.locationAction?.let { action ->
          { LocationButton(action, isLocating = form.isLocating, onAction = onAction) }
        },
    )
    HorizontalDivider()
    FieldRow(
      label = Strings.commonCategory,
      value =
        when {
          form.isOffBudget -> Strings.commonOffBudget
          form.isTransfer -> Strings.transactionsTransfer
          else -> form.categoryName
        },
      enabled = !form.isOffBudget && !form.isTransfer,
      onClick = { onEdit(Category) },
    )
    HorizontalDivider()
    FieldRow(
      label = Strings.commonAccount,
      value = form.accountName,
      onClick = { onEdit(Account) },
    )
    HorizontalDivider()
    FieldRow(
      label = Strings.commonDate,
      value = "${draft.date.dayOfWeek.stringLong()} ${draft.date.formatted()}",
      onClick = { onEdit(Date) },
    )
    HorizontalDivider()
    ScheduleRow(form = form, onClick = { onEdit(ScheduleLink) })
    HorizontalDivider()
    NotesRow(notes = draft.notes, tags = form.options.tags, onClick = { onEdit(Notes) })
    HorizontalDivider()
    StatusRow(draft = draft, onUnlock = onUnlock, onAction = onAction)
  }
}

@Composable
private fun LocationButton(
  action: LocationAction,
  isLocating: Boolean,
  onAction: OnAction<EditTransactionAction>,
) =
  Box(modifier = Modifier.size(LocationButtonSize), contentAlignment = Center) {
    if (isLocating) {
      AktualProgressIndicator(size = LocationProgressSize, color = colors.textTertiary)
    } else {
      AktualIconButton(
        imageVector = AktualIcons.Location,
        contentDescription =
          when (action) {
            FindNearby -> Strings.transactionLocationFindNearby
            Save -> Strings.transactionLocationSave
          },
        onClick = {
          onAction(
            when (action) {
              FindNearby -> FindNearbyPayees
              Save -> SavePayeeLocation
            },
          )
        },
        size = LocationIconSize,
      )
    }
  }

// A schedule that's been deleted reads as none
@Composable
private fun ScheduleRow(form: TransactionForm, onClick: () -> Unit) {
  val schedule = form.schedule
  FieldRow(
    label = Strings.commonSchedule,
    value = schedule?.let { it.name ?: Strings.commonUnnamedSchedule },
    onClick = onClick,
  )
}

@Composable
private fun NotesRow(notes: String?, tags: ImmutableList<TagLabel>, onClick: () -> Unit) {
  val text = notes?.takeIf { it.isNotBlank() }
  FieldRow(
    label = Strings.commonNotes,
    value = text,
    onClick = onClick,
    valueContent =
      text?.let { str ->
        { modifier ->
          TaggedNotes(
            modifier = modifier,
            notes = str,
            tags = tags,
            fontSize = ValueSize,
            color = colors.text,
            maxLines = 2,
          )
        }
      },
  )
}

@Composable
private fun StatusRow(
  draft: TransactionFields,
  onUnlock: () -> Unit,
  onAction: OnAction<EditTransactionAction>,
) =
  if (draft.reconciled) {
    // Stays on until the unlock is confirmed
    SwitchRow(
      label = Strings.transactionReconciled,
      checked = true,
      onChange = { onUnlock() },
    )
  } else {
    SwitchRow(
      label = Strings.commonCleared,
      checked = draft.cleared,
      onChange = { onAction(SetCleared(it)) },
    )
  }

// Stands in for the amount and the fields card while the transaction loads, laid out like them.
// The shimmer goes on the content rather than the whole column, so the card keeps its colour
@Composable
internal fun ShimmerTransaction(modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)
  Column(
    modifier = modifier.fillMaxSize().centredForm(),
    verticalArrangement = Arrangement.spacedBy(CardSpacing),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(AmountPadding).shimmer(shimmer),
      horizontalAlignment = CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(AmountSpacing),
    ) {
      // A full-width bar the height of the toggle's labels and their padding
      Box(modifier = Modifier.width(ToggleWidth)) {
        Text(
          modifier = Modifier.padding(SlidingToggleItemPadding),
          text = "",
          style = lineStyle(ToggleTextSize),
        )
        ShimmerBlock(modifier = Modifier.matchParentSize(), shape = ButtonShape)
      }

      val lineColor = colors.formInputBorder
      Box(
        modifier =
          Modifier.drawBehind { underline(lineColor, UnderlineWidth.toPx()) }
            .padding(UnderlinePadding),
      ) {
        ShimmerAmount()
      }
    }

    DetailCard {
      SHIMMER_VALUE_WIDTHS.fastForEachIndexed { index, width ->
        if (index > 0) HorizontalDivider()
        ShimmerFieldRow(shimmer = shimmer, valueWidth = width)
      }
      HorizontalDivider()
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = FieldRowHeight)
            .padding(SwitchRowPadding)
            .shimmer(shimmer),
        verticalAlignment = CenterVertically,
      ) {
        Box(modifier = Modifier.weight(1f)) {
          ShimmerLine(
            modifier = Modifier.width(ShimmerLabelWidth),
            style = lineStyle(FieldLabelSize),
          )
        }
        ShimmerBlock(
          modifier = Modifier.size(ShimmerSwitchWidth, ShimmerSwitchHeight),
          shape = CircleShape,
        )
      }
    }
  }
}

// Sized by a hidden digit styled like HeroAmount's text. An empty text, as ShimmerLine uses, takes
// the theme's body line height on Android, which is far shorter than the amount's
@Composable
private fun ShimmerAmount() =
  Box(modifier = Modifier.width(ShimmerAmountWidth)) {
    Text(
      text = EMPTY_AMOUNT,
      fontSize = HeroAmountSize,
      fontWeight = Bold,
      letterSpacing = HeroAmountTracking,
      color = Color.Transparent,
      style = LocalTextStyle.current.tabular(),
      maxLines = 1,
    )
    Box(modifier = Modifier.matchParentSize(), contentAlignment = Center) {
      ShimmerBlock(modifier = Modifier.fillMaxWidth().fillMaxHeight(SHIMMER_AMOUNT_FRACTION))
    }
  }

@Composable
private fun ShimmerFieldRow(shimmer: Shimmer, valueWidth: Float) =
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = FieldRowHeight)
        .padding(FieldRowPadding)
        .shimmer(shimmer),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(FieldRowGap),
  ) {
    Box(modifier = Modifier.width(FieldLabelWidth)) {
      ShimmerLine(modifier = Modifier.width(ShimmerLabelWidth), style = lineStyle(FieldLabelSize))
    }
    Box(modifier = Modifier.weight(1f)) {
      ShimmerLine(modifier = Modifier.fillMaxWidth(valueWidth), style = lineStyle(ValueSize))
    }
    Icon(
      modifier = Modifier.size(ChevronSize),
      imageVector = AktualIcons.CheveronRight,
      contentDescription = null,
      tint = colors.textTertiary,
    )
  }

@Composable
@ReadOnlyComposable
private fun lineStyle(fontSize: TextUnit): TextStyle =
  LocalTextStyle.current.merge(fontSize = fontSize)

/** Keep in sync with ShimmerTransaction */
@Composable
internal fun HeroAmount(
  amount: Amount,
  typed: String,
  isTyping: Boolean,
  isSelected: Boolean,
  isIncome: Boolean,
  isValid: Boolean,
  onClick: () -> Unit,
  onPaste: (String) -> Unit,
  modifier: Modifier = Modifier,
  fontSize: TextUnit = HeroAmountSize,
  cursorHeight: Dp = CursorHeight,
) {
  val lineColor = if (isTyping) colors.accent else colors.formInputBorder
  val textColor =
    when {
      isTyping && !isValid -> colors.errorText
      amount == Zero -> colors.textTertiary
      isIncome -> colors.numberPositive
      else -> colors.numberNegative
    }
  val menu = remember { AmountMenuState() }
  val showSelection = isTyping && isSelected
  val selectionColor = LocalTextSelectionColors.current.backgroundColor
  Row(
    modifier =
      modifier
        .amountClickable(menu, label = Strings.commonAmount, onClick = onClick)
        .drawBehind { underline(lineColor, UnderlineWidth.toPx()) }
        .padding(UnderlinePadding),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(CursorGap),
  ) {
    Text(
      modifier = Modifier.selectionHighlight(showSelection, selectionColor),
      text =
        if (isTyping) {
          AnnotatedString(keypadDisplayText(typed.ifEmpty { EMPTY_AMOUNT }))
        } else {
          amount.abs().formattedText()
        },
      fontSize = fontSize,
      fontWeight = Bold,
      letterSpacing = HeroAmountTracking,
      color = textColor,
      style = LocalTextStyle.current.tabular(),
      maxLines = 1,
    )
    if (isTyping && !showSelection) {
      Box(
        modifier = Modifier.size(CursorWidth, cursorHeight).background(colors.accent),
      )
    }
    AmountMenu(
      menu = menu,
      copyText = if (isTyping) typed else amount.toInputText(),
      onPaste = onPaste,
    )
  }
}

/** Keep in sync with ShimmerTransaction */
@Composable
internal fun FieldRow(
  label: String,
  value: String?,
  onClick: () -> Unit,
  enabled: Boolean = true,
  minHeight: Dp = FieldRowHeight,
  valueContent: (@Composable (Modifier) -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
) =
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(enabled = enabled, onClickLabel = label, onClick = onClick)
        .heightIn(min = minHeight)
        .padding(FieldRowPadding),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(FieldRowGap),
  ) {
    Text(
      modifier = Modifier.width(FieldLabelWidth),
      text = label,
      fontSize = FieldLabelSize,
      color = colors.textTertiary,
    )
    if (valueContent != null) {
      valueContent(Modifier.weight(1f))
    } else {
      Text(
        modifier = Modifier.weight(1f),
        text = value ?: Strings.commonNone,
        fontSize = ValueSize,
        color = if (value == null || !enabled) colors.textTertiary else colors.text,
        fontStyle = if (value == null) Italic else null,
        maxLines = 2,
        overflow = Ellipsis,
      )
    }
    trailingContent?.invoke()
    if (enabled) {
      Icon(
        modifier = Modifier.size(ChevronSize),
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
        tint = colors.textTertiary,
      )
    }
  }

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
        .heightIn(min = FieldRowHeight)
        .padding(SwitchRowPadding),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(FieldRowGap),
  ) {
    Text(
      modifier = Modifier.weight(1f),
      text = label,
      fontSize = FieldLabelSize,
      color = colors.textTertiary,
    )

    Switch(checked = checked, onCheckedChange = null, colors = colors.switch())
  }

internal fun DrawScope.underline(color: Color, width: Float) =
  drawLine(
    color = color,
    start = Offset(x = 0f, y = size.height),
    end = Offset(x = size.width, y = size.height),
    strokeWidth = width,
  )

internal fun Amount.abs(): Amount = if (this < Zero) -this else this

private fun Amount.signed(isIncome: Boolean): Amount = if (isIncome) abs() else -abs()

// A part's amount is typed and shown from its split's side, so an expense's parts read as positive
internal fun Amount.negatedIf(negate: Boolean): Amount = if (negate) -this else this

private val AmountPadding = PaddingValues(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 4.dp)
private val AmountSpacing = 12.dp
private val ToggleWidth = 200.dp
private val ToggleTextSize = textSizes.smallPlus
internal val UnderlineWidth = 2.dp
private val UnderlinePadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 4.dp)
internal val CursorGap = 2.dp
internal val CursorWidth = 2.dp
private val CursorHeight = 40.dp
internal val FieldRowHeight = 48.dp
private val FieldRowPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
private val LocationButtonSize = 32.dp
private val LocationIconSize = 20.dp
private val LocationProgressSize = 18.dp
private val SwitchRowPadding = PaddingValues(horizontal = 16.dp)
private val FieldRowGap = 12.dp
private val FieldLabelWidth = 84.dp
internal val FieldLabelSize = textSizes.smallPlus
private val ChevronSize = 16.dp
internal const val EMPTY_AMOUNT = "0"
private val ShimmerAmountWidth = 140.dp
// The digits' height as a share of the amount's line
private const val SHIMMER_AMOUNT_FRACTION = 0.65f
private val ShimmerLabelWidth = 56.dp
private val ShimmerSwitchWidth = 52.dp
private val ShimmerSwitchHeight = 32.dp
// Payee, category, account, date, schedule and notes, as fractions of the value's width
private val SHIMMER_VALUE_WIDTHS = listOf(0.6f, 0.45f, 0.5f, 0.7f, 0.3f, 0.4f)
