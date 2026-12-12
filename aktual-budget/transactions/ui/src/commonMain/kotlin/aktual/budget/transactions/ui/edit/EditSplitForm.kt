package aktual.budget.transactions.ui.edit

import aktual.budget.model.Amount
import aktual.budget.model.toSignedInputText
import aktual.budget.tags.domain.TagLabel
import aktual.budget.transactions.ui.tabularFigures
import aktual.budget.transactions.vm.edit.SplitPartForm
import aktual.budget.transactions.vm.edit.TransactionForm
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Delete
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.OnAction
import aktual.core.ui.formatted
import aktual.core.ui.formattedString
import aktual.core.ui.formattedText
import aktual.core.ui.keypadDisplayText
import aktual.core.ui.stringLong
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterStart
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

// The split edit artboard of option A: a smaller total, since the parts' amounts matter more
@Composable
internal fun SplitTotal(
  amount: Amount,
  typed: String,
  isTyping: Boolean,
  isSelected: Boolean,
  isIncome: Boolean,
  isValid: Boolean,
  onClick: () -> Unit,
  onPaste: (String) -> Unit,
  modifier: Modifier = Modifier,
) =
  Column(
    modifier = modifier.fillMaxWidth().padding(TotalPadding),
    horizontalAlignment = CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(TotalSpacing),
  ) {
    HeroAmount(
      amount = amount,
      typed = typed,
      isTyping = isTyping,
      isSelected = isSelected,
      isIncome = isIncome,
      isValid = isValid,
      onClick = onClick,
      onPaste = onPaste,
      fontSize = TotalSize,
      cursorHeight = TotalCursorHeight,
    )
    Text(
      text =
        if (isIncome) Strings.transactionSplitTotalIncome else Strings.transactionSplitTotalExpense,
      fontSize = TotalLabelSize,
      color = colors.textTertiary,
    )
  }

// The payee on a row of its own, then the account and date side by side
@Composable
internal fun SplitFieldsCard(form: TransactionForm, onEdit: (EditField) -> Unit) = DetailCard {
  val date = form.draft.date
  FieldRow(
    label = Strings.commonPayee,
    value = form.payeeName,
    showChevron = false,
    minHeight = CompactRowHeight,
    onClick = { onEdit(Payee) },
  )
  HorizontalDivider()
  Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
    CompactField(
      modifier = Modifier.weight(1f),
      label = Strings.commonAccount,
      value = form.accountName,
      onClick = { onEdit(Account) },
    )
    VerticalDivider()
    CompactField(
      modifier = Modifier.weight(1f),
      label = Strings.commonDate,
      value = "${date.dayOfWeek.stringLong()} ${date.formatted()}",
      onClick = { onEdit(Date) },
    )
  }
}

@Composable
private fun CompactField(
  label: String,
  value: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) =
  Box(
    modifier =
      modifier
        .fillMaxHeight()
        .clickable(onClickLabel = label, onClick = onClick)
        .heightIn(min = CompactRowHeight)
        .padding(CompactFieldPadding),
    contentAlignment = CenterStart,
  ) {
    Text(
      text = value ?: Strings.commonNone,
      fontSize = CompactValueSize,
      color = if (value == null) colors.textTertiary else colors.text,
      fontStyle = if (value == null) Italic else null,
      maxLines = 2,
      overflow = Ellipsis,
    )
  }

// The parts, each with an amount that the keypad edits in place, and what's left to assign
// while they don't add up
@Composable
internal fun SplitParts(
  form: TransactionForm,
  fieldState: EditFieldState,
  isIncome: Boolean,
  onAction: OnAction<EditTransactionAction>,
  modifier: Modifier = Modifier,
) =
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(SplitHeaderPadding),
      verticalAlignment = CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = Strings.transactionSplitInto(form.parts.size),
        fontSize = SplitHeaderSize,
        fontWeight = SemiBold,
        color = colors.textSecondary,
      )
      AddSplitButton(onClick = { onAction(AddSplit) })
    }

    DetailCard {
      form.parts.fastForEachIndexed { index, part ->
        if (index > 0) HorizontalDivider()
        PartRow(
          part = part,
          isOffBudget = form.isOffBudget,
          isIncome = isIncome,
          tags = form.options.tags,
          fieldState = fieldState,
          onAction = onAction,
        )
      }
    }

    val remaining = form.splitRemaining
    if (remaining != null) {
      RemainingBanner(
        modifier = Modifier.padding(top = BannerInset),
        remaining = remaining.negatedIf(!isIncome),
        onFill = {
          val target = fillTarget(form, fieldState.active)
          if (fieldState.isTypingAmount) fieldState.close()
          onAction(FillRemaining(target))
        },
      )
    }
  }

// The part whose amount is being typed, or else the first one without an amount, or the last
private fun fillTarget(form: TransactionForm, active: ActiveField?) =
  active?.part
    ?: form.parts.firstOrNull { it.part.amount == Zero }?.part?.id
    ?: form.parts.last().part.id

@Composable
private fun AddSplitButton(onClick: () -> Unit) =
  AktualButton(
    kind = Tonal,
    modifier = Modifier.height(AddSplitHeight),
    icon = AktualIcons.Add,
    text = Strings.commonAddSplit,
    contentPadding = AddSplitPadding,
    onClick = onClick,
  )

@Composable
private fun PartRow(
  part: SplitPartForm,
  isOffBudget: Boolean,
  isIncome: Boolean,
  tags: ImmutableList<TagLabel>,
  fieldState: EditFieldState,
  onAction: OnAction<EditTransactionAction>,
) {
  val id = part.part.id
  val amount = part.part.amount
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = PartRowHeight).padding(PartRowPadding),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(PartRowGap),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      PartText(
        text =
          when {
            isOffBudget -> Strings.commonOffBudget
            part.isTransfer -> Strings.transactionsTransfer
            else -> part.categoryName
          },
        placeholder = Strings.transactionSplitChooseCategory,
        label = Strings.commonCategory,
        fontSize = ValueSize,
        enabled = !isOffBudget && !part.isTransfer,
        onClick = { fieldState.edit(Category, id) },
      )
      Row {
        PartText(
          modifier = Modifier.maxWidthFraction(PART_PAYEE_FRACTION),
          text = part.payeeName,
          placeholder = Strings.transactionSplitAddPayee,
          label = Strings.commonPayee,
          fontSize = PartDetailSize,
          onClick = { fieldState.edit(Payee, id) },
        )
        PartText(
          modifier = Modifier.weight(1f, fill = false),
          text = part.part.notes?.takeIf { it.isNotBlank() },
          placeholder = Strings.transactionSplitAddNote,
          label = Strings.commonNotes,
          fontSize = PartDetailSize,
          tags = tags,
          onClick = { fieldState.edit(Notes, id) },
        )
      }
    }

    val isTyping = fieldState.active == ActiveField(EditField.Amount, id)
    PartAmount(
      amount = amount,
      shown = amount.negatedIf(!isIncome),
      typed = fieldState.amountText.text.toString(),
      isTyping = isTyping,
      isSelected = isTyping && fieldState.isAmountSelected,
      isValid = fieldState.amountText.isValidAmount(),
      onClick = { fieldState.selectAmount(amount.negatedIf(!isIncome).toSignedInputText(), id) },
      onPaste = { fieldState.pasteAmount(it, id) },
    )

    AktualIconButton(
      imageVector = AktualIcons.Delete,
      contentDescription = Strings.transactionSplitRemove,
      size = RemoveIconSize,
      onClick = {
        if (fieldState.active?.part == id) fieldState.close()
        onAction(RemoveSplit(id))
      },
    )
  }
}

// Measured before the note, so without a limit a long payee would take the note's space
private fun Modifier.maxWidthFraction(fraction: Float): Modifier =
  layout { measurable, constraints ->
    val maxWidth = (constraints.maxWidth * fraction).roundToInt()
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = maxWidth))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
  }

@Composable
private fun PartText(
  text: String?,
  placeholder: String,
  label: String,
  fontSize: TextUnit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  tags: ImmutableList<TagLabel>? = null,
) {
  val textModifier =
    modifier
      .clip(ChipShape)
      .clickable(enabled = enabled, onClickLabel = label, onClick = onClick)
      .padding(PartTextPadding)
  if (text != null && tags != null) {
    TaggedNotes(
      modifier = textModifier,
      notes = text,
      tags = tags,
      fontSize = fontSize,
      color = if (enabled) colors.text else colors.textTertiary,
    )
  } else {
    Text(
      modifier = textModifier,
      text = text ?: placeholder,
      fontSize = fontSize,
      color = if (text == null || !enabled) colors.textTertiary else colors.text,
      maxLines = 1,
      overflow = Ellipsis,
    )
  }
}

// shown is the amount from the split's side, so a part of an expense reads as positive
@Composable
private fun PartAmount(
  amount: Amount,
  shown: Amount,
  typed: String,
  isTyping: Boolean,
  isSelected: Boolean,
  isValid: Boolean,
  onClick: () -> Unit,
  onPaste: (String) -> Unit,
) {
  val textColor =
    when {
      isTyping && !isValid -> colors.errorText
      amount == Zero -> colors.textTertiary
      amount > Zero -> colors.numberPositive
      else -> colors.numberNegative
    }
  val highlight =
    if (isTyping) {
      Modifier.background(colors.formInputBackgroundSelected)
        .border(PartAmountBorder, colors.formInputBorderSelected, PartAmountShape)
    } else {
      Modifier
    }
  val menu = remember { AmountMenuState() }
  val selectionColor = LocalTextSelectionColors.current.backgroundColor
  Row(
    modifier =
      Modifier.widthIn(min = PartAmountWidth)
        .height(PartAmountHeight)
        .clip(PartAmountShape)
        .then(highlight)
        .amountClickable(menu, label = Strings.commonAmount, onClick = onClick)
        .padding(PartAmountPadding),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(CursorGap, Alignment.End),
  ) {
    Text(
      modifier = Modifier.selectionHighlight(isSelected, selectionColor),
      text =
        if (isTyping) {
          AnnotatedString(keypadDisplayText(typed.ifEmpty { EMPTY_AMOUNT }))
        } else {
          shown.formattedText()
        },
      fontSize = ValueSize,
      color = textColor,
      style = tabularFigures(),
      maxLines = 1,
    )
    if (isTyping && !isSelected) {
      Box(
        modifier = Modifier.size(CursorWidth, PartCursorHeight).background(colors.accent),
      )
    }
    AmountMenu(
      menu = menu,
      copyText = if (isTyping) typed else shown.toSignedInputText(),
      onPaste = onPaste,
    )
  }
}

// remaining is from the split's side too: positive while there's some of the total left
@Composable
private fun RemainingBanner(remaining: Amount, onFill: () -> Unit, modifier: Modifier = Modifier) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .background(colors.warningBackground, BannerShape)
        .padding(BannerPadding),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(BannerGap),
  ) {
    Text(
      modifier = Modifier.weight(1f),
      text =
        if (remaining > Zero) {
          Strings.transactionSplitLeft(remaining.formattedString())
        } else {
          Strings.transactionSplitOver((-remaining).formattedString())
        },
      fontSize = BannerTextSize,
      color = colors.warningTextDark,
    )
    Text(
      modifier =
        Modifier.clip(FillShape)
          .border(FillBorder, colors.warningText, FillShape)
          .clickable(onClick = onFill)
          .padding(FillPadding),
      text = Strings.transactionSplitFill,
      fontSize = FillTextSize,
      fontWeight = SemiBold,
      color = colors.warningText,
    )
  }

private val TotalPadding = PaddingValues(start = 8.dp, top = 4.dp, end = 8.dp)
private val TotalSpacing = 4.dp
private val TotalSize = textSizes.displayPlus
private val TotalCursorHeight = 32.dp
private val TotalLabelSize = textSizes.small
private val CompactRowHeight = 44.dp
private val CompactFieldPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
private val CompactValueSize = textSizes.medium
private val ChipShape = RoundedCornerShape(6.dp)
private val AddSplitHeight = 32.dp
private val AddSplitPadding = PaddingValues(horizontal = 10.dp)
private val PartRowHeight = 56.dp
private val PartRowPadding = PaddingValues(start = 8.dp, top = 4.dp, bottom = 4.dp)
private val PartRowGap = 4.dp
private val PartTextPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
private val PartDetailSize = textSizes.small
private const val PART_PAYEE_FRACTION = 0.6f
private val PartAmountWidth = 86.dp
private val PartAmountHeight = 36.dp
private val PartAmountShape = RoundedCornerShape(6.dp)
private val PartAmountBorder = 2.dp
private val PartAmountPadding = PaddingValues(horizontal = 8.dp)
private val PartCursorHeight = 18.dp
private val RemoveIconSize = 16.dp
private val BannerInset = 10.dp
private val BannerShape = RoundedCornerShape(8.dp)
private val BannerPadding = PaddingValues(start = 14.dp, top = 6.dp, end = 6.dp, bottom = 6.dp)
private val BannerGap = 8.dp
private val BannerTextSize = textSizes.smallPlus
private val FillShape = RoundedCornerShape(15.dp)
private val FillBorder = 1.dp
private val FillPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
private val FillTextSize = textSizes.small
