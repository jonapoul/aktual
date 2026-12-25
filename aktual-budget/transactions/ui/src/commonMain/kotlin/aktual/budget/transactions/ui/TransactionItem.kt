package aktual.budget.transactions.ui

import aktual.budget.model.Amount
import aktual.budget.model.TagId
import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionsDensity
import aktual.budget.tags.domain.TagLabel
import aktual.budget.transactions.ui.edit.TaggedNotes
import aktual.budget.transactions.vm.SpecialCategory
import aktual.budget.transactions.vm.Transaction
import aktual.core.icons.AktualIcons
import aktual.core.icons.ArrowsSynchronize
import aktual.core.icons.Calendar3
import aktual.core.icons.CheckCircle1
import aktual.core.icons.LeftArrow2
import aktual.core.icons.LockClosed
import aktual.core.icons.RightArrow2
import aktual.core.icons.Split
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AnimatedIcon
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.ExpandChevron
import aktual.core.ui.LocalDateFormat
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowMenuButtonSpace
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.formattedString
import aktual.core.ui.formattedText
import aktual.core.ui.redacted
import aktual.core.ui.stringShort
import aktual.core.ui.tabular
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** Comfortable and Compact. Keep in sync with [LedgerShimmerRow] */
@Composable
internal fun LedgerRow(
  transaction: Transaction,
  showDate: Boolean,
  modifier: Modifier = Modifier,
  dimens: LedgerDimens = LocalLedgerDimens.current,
  tags: ImmutableList<TagLabel> = LocalTagLabels.current,
  parts: SplitParts = Collapsed,
  onToggleSplit: () -> Unit = {},
  onOpen: () -> Unit = {},
  onTagClick: ((TagId) -> Unit)? = null,
  onToggleClearedState: () -> Unit = {},
  menuButton: @Composable () -> Unit = { RowMenuButtonSpacer() },
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = dimens.rowHeight)
        .then(rowClick(transaction, parts, onToggleSplit, onOpen)),
    verticalAlignment = CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.align(Alignment.Top).width(dimens.railWidth).padding(top = dimens.railTop),
      contentAlignment = TopCenter,
    ) {
      if (showDate) DateRail(transaction.date, dimens)
    }

    Column(modifier = Modifier.weight(1f).padding(vertical = dimens.rowVertical)) {
      PayeeText(transaction, dimens)
      SecondLine(transaction, dimens, parts)
      val notes = transaction.notes
      if (dimens.showNotes && !notes.isNullOrBlank()) {
        TaggedNotes(
          notes = notes,
          tags = tags,
          fontSize = dimens.secondLineSize,
          color = colors.textSecondary,
          onTagClick = onTagClick,
        )
      }
    }

    Column(
      modifier =
        Modifier.padding(
          start = dimens.contentGap,
          end = if (dimens.isReconciling) 0.dp else dimens.rowEnd,
        ),
      horizontalAlignment = Alignment.End,
    ) {
      AmountText(transaction.amount, dimens)
      if (dimens.showBalance) BalanceText(transaction.balance, dimens)
    }

    if (dimens.isReconciling) {
      ClearedToggle(
        modifier = Modifier.width(DenseColumns.cleared + dimens.rowEnd).height(dimens.rowHeight),
        transaction = transaction,
        onToggle = onToggleClearedState,
      )
    }

    menuButton()
  }
}

// Clears or unclears the row, or asks to unlock it if it's reconciled. As upstream's
// ClearedStatusIcon in TransactionListItem.tsx
@Composable
private fun ClearedToggle(
  transaction: Transaction,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val description =
    when {
      transaction.reconciled -> Strings.transactionsReconcileUnlock
      transaction.cleared -> Strings.transactionsReconcileUnclear
      else -> Strings.transactionsReconcileClear
    }
  Box(
    modifier = modifier.clickable(onClickLabel = description, onClick = onToggle),
    contentAlignment = Center,
  ) {
    val tint by
      animateColorAsState(
        if (transaction.reconciled || transaction.cleared) {
          colors.noticeTextLight
        } else {
          colors.textTertiary
        },
      )
    AnimatedIcon(
      modifier = Modifier.size(16.dp),
      imageVector =
        if (transaction.reconciled) AktualIcons.LockClosed else AktualIcons.CheckCircle1,
      contentDescription = description,
      tint = tint,
    )
  }
}

@Composable
private fun DateRail(date: LocalDate, dimens: LedgerDimens) {
  val month = date.month.stringShort().take(LABEL_LENGTH).uppercase()
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = date.day.toString(),
      fontSize = dimens.dayNumberSize,
      lineHeight = dimens.dayNumberSize * DAY_NUMBER_LINE_HEIGHT,
      fontWeight = Bold,
      color = colors.tableText,
      maxLines = 1,
    )

    Text(
      text = if (dimens.isDateOrder) month else "$month ’${date.shortYear()}",
      fontSize = dimens.weekdaySize,
      fontWeight = SemiBold,
      color = colors.textSecondary,
      maxLines = 1,
    )
  }
}

@Composable
private fun SecondLine(transaction: Transaction, dimens: LedgerDimens, parts: SplitParts) =
  CategoryLine(
    transaction = transaction,
    parts = parts,
    text =
      categoryText(
        transaction = transaction,
        parts = parts,
        needsCategory = Strings.transactionsNeedsCategory,
        account = transaction.account.takeIf { dimens.showAccount },
      ),
    dimens = dimens,
  )

// The category, or what stands in for it, with the split marker before it
@Composable
private fun CategoryLine(
  transaction: Transaction,
  parts: SplitParts,
  text: AnnotatedString,
  dimens: LedgerDimens,
  modifier: Modifier = Modifier,
) =
  Row(
    modifier = modifier,
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(SplitIconGap),
  ) {
    if (transaction.split != None) {
      Icon(
        modifier = Modifier.size(SplitIconSize),
        imageVector = AktualIcons.Split,
        contentDescription = null,
        tint = if (transaction.splitRemaining == null) colors.textSecondary else colors.warningText,
      )
    }

    Text(
      modifier = Modifier.weight(1f, fill = false),
      text = text,
      fontSize = dimens.secondLineSize,
      color = colors.textSecondary,
      overflow = Ellipsis,
      maxLines = 1,
    )

    if (transaction.isExpandable(parts)) {
      ExpandChevron(
        modifier = Modifier.size(ChevronSize),
        isExpanded = parts == Expanded,
        style = DownToUp,
        contentDescription = null,
        tint = colors.textSecondary,
      )
    }
  }

@Composable
private fun categoryText(
  transaction: Transaction,
  parts: SplitParts,
  needsCategory: String,
  account: String? = null,
): AnnotatedString {
  val split = Strings.transactionsSplit
  val shown = transaction.children.size
  val total = transaction.totalChildren
  val shownParts =
    if (parts == Pinned && shown > 0) Plurals.transactionsSplitParts(total, shown, total) else null
  val warning = SpanStyle(color = colors.warningText, fontWeight = SemiBold)
  val remaining =
    transaction.splitRemaining?.let { Strings.transactionsSplitRemaining(it.formattedString()) }
  val special = transaction.specialCategory?.label()

  return buildAnnotatedString {
    val category = transaction.category
    when {
      transaction.split == Parent -> {
        withStyle(SpanStyle(fontStyle = Italic)) { append(split) }
        if (shownParts != null) append(", $shownParts")
        if (remaining != null) {
          append(", ")
          withStyle(warning) { append(remaining) }
        }
      }

      // Wins over a real category, as upstream's prettyCategory does
      special != null -> withStyle(SpanStyle(fontStyle = Italic)) { append(special) }

      transaction.needsCategory -> withStyle(warning) { append(needsCategory) }

      category != null -> append(category)
    }

    if (account != null) {
      if (length > 0) append(", ")
      append(account)
    }
  }
    .redacted()
}

@Composable
private fun PayeeText(
  transaction: Transaction,
  dimens: LedgerDimens,
  modifier: Modifier = Modifier,
) {
  val payee = transaction.payeeLabel()?.takeIf { it.isNotBlank() }
  val missing =
    if (transaction.split == Parent) Strings.transactionsSplitNoPayee else Strings.commonNoPayee
  Row(
    modifier = modifier,
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(TransferIconGap),
  ) {
    transaction.scheduleIcon()?.let { icon ->
      Icon(
        modifier = Modifier.size(TransferIconSize),
        imageVector = icon,
        contentDescription = null,
        tint = colors.tableText,
      )
    }

    val transferIcon =
      when (transaction.transfer) {
        To -> AktualIcons.RightArrow2
        From -> AktualIcons.LeftArrow2
        null -> null
      }
    if (transferIcon != null) {
      Icon(
        modifier = Modifier.size(TransferIconSize),
        imageVector = transferIcon,
        contentDescription = null,
        tint = colors.tableText,
      )
    }

    Text(
      text = payee ?: missing,
      fontSize = dimens.payeeSize,
      fontWeight = dimens.payeeWeight,
      fontStyle = if (payee == null) Italic else null,
      color = if (payee == null) colors.textSecondary else colors.tableText,
      overflow = Ellipsis,
      maxLines = 1,
    )
  }
}

@Composable
internal fun SpecialCategory.label(): String =
  when (this) {
    OffBudget -> Strings.commonOffBudget
    Transfer -> Strings.transactionsTransfer
  }

@Composable
internal fun Transaction.payeeLabel(): String? =
  when (transfer) {
    To -> Strings.transactionsTransferTo(payee.orEmpty())
    From -> Strings.commonTransferFrom(payee.orEmpty())
    null -> payee
  }

internal fun Transaction.scheduleIcon(): ImageVector? =
  when (scheduleRecurring) {
    true -> AktualIcons.ArrowsSynchronize
    false -> AktualIcons.Calendar3
    null -> null
  }

private fun Transaction.isExpandable(parts: SplitParts) =
  split == Parent && parts != Pinned && children.isNotEmpty()

// Tapping a split opens and closes its parts, each of which opens the whole split. Other rows open
// straight away
@Composable
private fun rowClick(
  transaction: Transaction,
  parts: SplitParts,
  onToggleSplit: () -> Unit,
  onOpen: () -> Unit,
): Modifier {
  if (!transaction.isExpandable(parts)) return Modifier.clickable(onClick = onOpen)
  val expanded = parts == Expanded
  val state =
    if (expanded) Strings.transactionsSplitExpanded else Strings.transactionsSplitCollapsed
  return Modifier.toggleable(value = expanded, onValueChange = { onToggleSplit() }).semantics {
    stateDescription = state
  }
}

/** Dense. Keep in sync with [LedgerShimmerRow] */
@Composable
internal fun LedgerTableRow(
  transaction: Transaction,
  modifier: Modifier = Modifier,
  dimens: LedgerDimens = LocalLedgerDimens.current,
  parts: SplitParts = Collapsed,
  onToggleSplit: () -> Unit = {},
  onOpen: () -> Unit = {},
  onToggleClearedState: () -> Unit = {},
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(dimens.rowHeight)
        .then(rowClick(transaction, parts, onToggleSplit, onOpen))
        .padding(horizontal = dimens.rowEnd),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(dimens.contentGap),
  ) {
    Text(
      modifier = Modifier.width(dimens.dateColumn),
      text = transaction.date.denseText(withYear = !dimens.isDateOrder),
      fontSize = dimens.secondLineSize,
      color = colors.textSecondary,
      style = LocalTextStyle.current.tabular(),
      maxLines = 1,
    )

    PayeeText(transaction, dimens, Modifier.weight(DenseColumns.PAYEE_WEIGHT))

    CategoryLine(
      modifier = Modifier.weight(DenseColumns.CATEGORY_WEIGHT),
      transaction = transaction,
      parts = parts,
      text = categoryText(transaction, parts, needsCategory = Strings.commonNone),
      dimens = dimens,
    )

    AmountText(transaction.amount, dimens, Modifier.width(dimens.amountColumn))
    if (dimens.showBalance) {
      BalanceText(transaction.balance, dimens, Modifier.width(dimens.balanceColumn))
    }
    if (dimens.isReconciling) {
      ClearedToggle(
        modifier = Modifier.width(DenseColumns.cleared).height(dimens.rowHeight),
        transaction = transaction,
        onToggle = onToggleClearedState,
      )
    }
  }
}

// The parts of a split, on an inset under their parent's row
@Composable
internal fun SplitChildren(
  parent: Transaction,
  modifier: Modifier = Modifier,
  dimens: LedgerDimens = LocalLedgerDimens.current,
  onOpen: (TransactionId) -> Unit = {},
) {
  when (dimens.density) {
    // The inset runs from the payee column to the screen edge, so amounts line up with the parent's
    Comfortable,
    Compact -> {
      Column(
        modifier =
          modifier
            .fillMaxWidth()
            .padding(start = dimens.railWidth, bottom = dimens.rowVertical)
            .background(colors.tableRowHeaderBackground)
            .padding(vertical = SplitInsetVertical),
      ) {
        parent.children.fastForEach { child ->
          SplitChildRow(child, parent, dimens, onOpen = { onOpen(child.id) })
        }
      }
    }

    Dense -> {
      Column(modifier = modifier.fillMaxWidth().background(colors.tableRowHeaderBackground)) {
        parent.children.fastForEach { child ->
          SplitChildTableRow(child, parent, dimens, onOpen = { onOpen(child.id) })
        }
      }
    }
  }
}

@Composable
private fun SplitChildRow(
  child: Transaction,
  parent: Transaction,
  dimens: LedgerDimens,
  onOpen: () -> Unit,
) =
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .height(dimens.childRowHeight)
        .clickable(onClick = onOpen)
        .padding(start = SplitInsetStart, end = dimens.rowEnd + RowMenuButtonSpace),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(dimens.contentGap),
  ) {
    val category =
      categoryText(child, parts = Collapsed, needsCategory = Strings.transactionsNeedsCategory)
    val payee = child.payeeUnlike(parent)
    val payeeStyle = SpanStyle(color = colors.tableText)

    Text(
      modifier = Modifier.weight(1f),
      text =
        buildAnnotatedString {
          if (payee != null) {
            withStyle(payeeStyle) { append(payee) }
            if (category.isNotEmpty()) append(", ")
          }
          append(category)
        },
      fontSize = dimens.secondLineSize,
      color = colors.textSecondary,
      overflow = Ellipsis,
      maxLines = 1,
    )

    AmountText(child.amount, dimens, fontSize = dimens.childAmountSize, fontWeight = Normal)
  }

@Composable
private fun SplitChildTableRow(
  child: Transaction,
  parent: Transaction,
  dimens: LedgerDimens,
  onOpen: () -> Unit,
) =
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .height(dimens.childRowHeight)
        .clickable(onClick = onOpen)
        .padding(horizontal = dimens.rowEnd),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(dimens.contentGap),
  ) {
    Box(modifier = Modifier.width(dimens.dateColumn))

    Text(
      modifier = Modifier.weight(DenseColumns.PAYEE_WEIGHT),
      text = child.payeeUnlike(parent).orEmpty(),
      fontSize = dimens.secondLineSize,
      color = colors.tableText,
      overflow = Ellipsis,
      maxLines = 1,
    )

    Text(
      modifier = Modifier.weight(DenseColumns.CATEGORY_WEIGHT),
      text = categoryText(child, parts = Collapsed, needsCategory = Strings.commonNone),
      fontSize = dimens.secondLineSize,
      color = colors.textSecondary,
      overflow = Ellipsis,
      maxLines = 1,
    )

    AmountText(
      amount = child.amount,
      dimens = dimens,
      modifier = Modifier.width(dimens.amountColumn),
      fontSize = dimens.childAmountSize,
      fontWeight = Normal,
    )
    if (dimens.showBalance) Box(modifier = Modifier.width(dimens.balanceColumn))
  }

// A part only names its payee when it differs from the one on the parent's row
@Composable
private fun Transaction.payeeUnlike(parent: Transaction): String? =
  payeeLabel().takeIf { payee != parent.payee || transfer != parent.transfer }

@Composable
private fun AmountText(
  amount: Amount,
  dimens: LedgerDimens,
  modifier: Modifier = Modifier,
  fontSize: TextUnit = dimens.amountSize,
  fontWeight: FontWeight = dimens.amountWeight,
) =
  Text(
    modifier = modifier,
    text = amount.formattedText(includeSign = true),
    fontSize = fontSize,
    fontWeight = fontWeight,
    color = amount.color(),
    textAlign = End,
    style = LocalTextStyle.current.tabular(),
    overflow = Ellipsis,
    maxLines = 1,
  )

@Composable
private fun BalanceText(balance: Amount?, dimens: LedgerDimens, modifier: Modifier = Modifier) =
  Text(
    modifier = modifier,
    text = balance?.formattedText() ?: AnnotatedString(""),
    fontSize = dimens.balanceSize,
    color = colors.textSecondary,
    textAlign = End,
    style = LocalTextStyle.current.tabular(),
    overflow = Ellipsis,
    maxLines = 1,
  )

@Composable
@ReadOnlyComposable
internal fun Amount.color(): Color = if (this > Zero) colors.numberPositive else colors.tableText

// The date format with a short year, or none, to fit the Dense column
@Composable
@ReadOnlyComposable
private fun LocalDate.denseText(withYear: Boolean): String {
  val day = day.twoDigits()
  val month = month.number.twoDigits()
  val year = if (withYear) shortYear() else null
  return when (LocalDateFormat.current) {
    MmDdYyyy -> listOfNotNull(month, day, year).joinToString("/")
    DdMmYyyy -> listOfNotNull(day, month, year).joinToString("/")
    YyyyMmDd -> listOfNotNull(year, month, day).joinToString("-")
    MmDdYyyyDot -> listOfNotNull(month, day, year).joinToString(".")
    DdMmYyyyDot -> listOfNotNull(day, month, year).joinToString(".")
    DdMmYyyyDash -> listOfNotNull(day, month, year).joinToString("-")
  }
}

private fun LocalDate.shortYear(): String = (year % YEARS_PER_CENTURY).twoDigits()

private fun Int.twoDigits(): String = toString().padStart(length = 2, padChar = '0')

/** Keep in sync with [LedgerRow] and [LedgerTableRow]. [index] varies the bar widths */
@Composable
@Suppress("LongMethod")
internal fun LedgerShimmerRow(
  index: Int,
  modifier: Modifier = Modifier,
) {
  val dimens = LocalLedgerDimens.current
  val widths = ShimmerWidths[index % ShimmerWidths.size]
  when (dimens.density) {
    Comfortable,
    Compact -> {
      Row(
        modifier =
          modifier.fillMaxWidth().heightIn(min = dimens.rowHeight).shimmer(rememberShimmer(Window)),
        verticalAlignment = CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.align(Alignment.Top).width(dimens.railWidth).padding(top = dimens.railTop),
          contentAlignment = TopCenter,
        ) {
          if (shimmerShowsDate(index)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              ShimmerLine(
                modifier = Modifier.width(ShimmerDayWidth),
                style =
                  textStyle(dimens.dayNumberSize, Bold)
                    .copy(lineHeight = dimens.dayNumberSize * DAY_NUMBER_LINE_HEIGHT),
              )
              ShimmerLine(
                modifier = Modifier.width(ShimmerMonthWidth),
                style = textStyle(dimens.weekdaySize, SemiBold),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).padding(vertical = dimens.rowVertical)) {
          ShimmerLine(
            modifier = Modifier.fillMaxWidth(widths.payee),
            style = textStyle(dimens.payeeSize, dimens.payeeWeight),
          )
          ShimmerLine(
            modifier = Modifier.fillMaxWidth(widths.category),
            style = textStyle(dimens.secondLineSize),
          )
        }

        Column(
          modifier =
            Modifier.padding(
              start = dimens.contentGap,
              end = if (dimens.isReconciling) 0.dp else dimens.rowEnd,
            ),
          horizontalAlignment = Alignment.End,
        ) {
          ShimmerLine(
            modifier = Modifier.width(ShimmerAmountWidth * widths.amount),
            style = textStyle(dimens.amountSize, dimens.amountWeight).tabular(),
          )
          if (dimens.showBalance) {
            ShimmerLine(
              modifier = Modifier.width(ShimmerBalanceWidth),
              style = textStyle(dimens.balanceSize).tabular(),
            )
          }
        }

        if (dimens.isReconciling) {
          ShimmerClearedToggle(Modifier.width(DenseColumns.cleared + dimens.rowEnd))
        }

        RowMenuButtonSpacer()
      }
    }

    Dense -> {
      Row(
        modifier =
          modifier
            .fillMaxWidth()
            .height(dimens.rowHeight)
            .padding(horizontal = dimens.rowEnd)
            .shimmer(rememberShimmer(Window)),
        verticalAlignment = CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimens.contentGap),
      ) {
        val small = textStyle(dimens.secondLineSize)
        Box(modifier = Modifier.width(dimens.dateColumn)) {
          ShimmerLine(modifier = Modifier.width(ShimmerDenseDateWidth), style = small)
        }

        Box(modifier = Modifier.weight(DenseColumns.PAYEE_WEIGHT)) {
          ShimmerLine(
            modifier = Modifier.fillMaxWidth(widths.payee),
            style = textStyle(dimens.payeeSize, dimens.payeeWeight),
          )
        }

        Box(modifier = Modifier.weight(DenseColumns.CATEGORY_WEIGHT)) {
          ShimmerLine(modifier = Modifier.fillMaxWidth(widths.category), style = small)
        }

        Box(modifier = Modifier.width(dimens.amountColumn), contentAlignment = CenterEnd) {
          ShimmerLine(
            modifier = Modifier.width(ShimmerAmountWidth * widths.amount),
            style = textStyle(dimens.amountSize, dimens.amountWeight),
          )
        }

        if (dimens.showBalance) {
          Box(modifier = Modifier.width(dimens.balanceColumn), contentAlignment = CenterEnd) {
            ShimmerLine(modifier = Modifier.width(ShimmerBalanceWidth), style = small)
          }
        }

        if (dimens.isReconciling) ShimmerClearedToggle(Modifier.width(DenseColumns.cleared))
      }
    }
  }
}

// Whether the placeholder at index starts a new day, so it has a date and a divider above it
internal fun shimmerShowsDate(index: Int): Boolean = index % SHIMMER_DAY_PATTERN != 1

@Composable
private fun ShimmerClearedToggle(modifier: Modifier = Modifier) =
  Box(modifier = modifier, contentAlignment = Center) {
    ShimmerBlock(Modifier.size(16.dp), shape = CircleShape)
  }

@Composable
@ReadOnlyComposable
private fun textStyle(fontSize: TextUnit, fontWeight: FontWeight? = null): TextStyle =
  LocalTextStyle.current.merge(fontSize = fontSize, fontWeight = fontWeight)

@Immutable
private data class ShimmerRowWidths(val payee: Float, val category: Float, val amount: Float)

private val ShimmerWidths =
  listOf(
    ShimmerRowWidths(payee = 0.45f, category = 0.3f, amount = 0.8f),
    ShimmerRowWidths(payee = 0.7f, category = 0.25f, amount = 1f),
    ShimmerRowWidths(payee = 0.35f, category = 0.4f, amount = 0.7f),
    ShimmerRowWidths(payee = 0.55f, category = 0.2f, amount = 0.9f),
    ShimmerRowWidths(payee = 0.6f, category = 0.35f, amount = 0.75f),
  )

private val ShimmerDayWidth = 20.dp
private val ShimmerMonthWidth = 24.dp
private val ShimmerAmountWidth = 64.dp
private val ShimmerBalanceWidth = 48.dp
private val ShimmerDenseDateWidth = 32.dp
private const val SHIMMER_DAY_PATTERN = 3

private val SplitIconSize = 12.dp
private val SplitIconGap = 4.dp
private val TransferIconSize = 12.dp
private val TransferIconGap = 4.dp
private val ChevronSize = 14.dp
private val SplitInsetStart = 12.dp
private val SplitInsetVertical = 2.dp
private const val DAY_NUMBER_LINE_HEIGHT = 1.1f
private const val LABEL_LENGTH = 3
private const val YEARS_PER_CENTURY = 100

@Preview
@Composable
private fun PreviewLedgerRow(
  @PreviewParameter(LedgerRowProvider::class) params: ColorParams<LedgerRowParams>,
) =
  PreviewWithColorParams(params) {
    WithLedgerDimens(density) {
      Column {
        when (density) {
          Comfortable,
          Compact -> LedgerRow(transaction, showDate = showDate, parts = parts)
          Dense -> LedgerTableRow(transaction, parts = parts)
        }
        if (parts != Collapsed) SplitChildren(transaction)
      }
    }
  }

@Preview
@Composable
private fun PreviewLedgerShimmerRow(
  @PreviewParameter(DensityProvider::class) params: ColorParams<TransactionsDensity>,
) =
  PreviewWithColorParams(params) {
    WithLedgerDimens(this) { LedgerShimmerRow(index = 0) }
  }

private data class LedgerRowParams(
  val density: TransactionsDensity,
  val transaction: Transaction,
  val showDate: Boolean = true,
  val parts: SplitParts = Collapsed,
)

private class LedgerRowProvider :
  ColorParamsProvider<LedgerRowParams>(
    "Comfortable basic" to LedgerRowParams(Comfortable, TRANSACTION_1),
    "Comfortable no date" to LedgerRowParams(Comfortable, TRANSACTION_2, showDate = false),
    "Comfortable third" to LedgerRowParams(Comfortable, TRANSACTION_3),
    "Comfortable uncategorised" to LedgerRowParams(Comfortable, TRANSACTION_UNCATEGORISED),
    "Comfortable no payee" to LedgerRowParams(Comfortable, TRANSACTION_1.copy(payee = null)),
    "Comfortable transfer" to LedgerRowParams(Comfortable, TRANSACTION_TRANSFER),
    "Comfortable transfer in" to LedgerRowParams(Comfortable, TRANSACTION_TRANSFER_IN),
    "Comfortable off budget" to LedgerRowParams(Comfortable, TRANSACTION_OFF_BUDGET),
    "Comfortable split" to LedgerRowParams(Comfortable, TRANSACTION_SPLIT),
    "Comfortable split expanded" to
      LedgerRowParams(Comfortable, TRANSACTION_SPLIT, parts = Expanded),
    "Comfortable split pinned" to LedgerRowParams(Comfortable, TRANSACTION_SPLIT, parts = Pinned),
    "Comfortable unbalanced split" to LedgerRowParams(Comfortable, TRANSACTION_SPLIT_UNBALANCED),
    "Comfortable split child" to LedgerRowParams(Comfortable, TRANSACTION_SPLIT_CHILD),
    "Compact basic" to LedgerRowParams(Compact, TRANSACTION_1),
    "Compact no date" to LedgerRowParams(Compact, TRANSACTION_2, showDate = false),
    "Compact third" to LedgerRowParams(Compact, TRANSACTION_3),
    "Compact uncategorised" to LedgerRowParams(Compact, TRANSACTION_UNCATEGORISED),
    "Compact transfer" to LedgerRowParams(Compact, TRANSACTION_TRANSFER),
    "Compact transfer in" to LedgerRowParams(Compact, TRANSACTION_TRANSFER_IN),
    "Compact off budget" to LedgerRowParams(Compact, TRANSACTION_OFF_BUDGET),
    "Compact split" to LedgerRowParams(Compact, TRANSACTION_SPLIT),
    "Compact split expanded" to LedgerRowParams(Compact, TRANSACTION_SPLIT, parts = Expanded),
    "Compact split pinned" to LedgerRowParams(Compact, TRANSACTION_SPLIT, parts = Pinned),
    "Compact unbalanced split" to LedgerRowParams(Compact, TRANSACTION_SPLIT_UNBALANCED),
    "Compact split child" to LedgerRowParams(Compact, TRANSACTION_SPLIT_CHILD),
    "Dense basic" to LedgerRowParams(Dense, TRANSACTION_1),
    "Dense third" to LedgerRowParams(Dense, TRANSACTION_3),
    "Dense uncategorised" to LedgerRowParams(Dense, TRANSACTION_UNCATEGORISED),
    "Dense transfer" to LedgerRowParams(Dense, TRANSACTION_TRANSFER),
    "Dense transfer in" to LedgerRowParams(Dense, TRANSACTION_TRANSFER_IN),
    "Dense off budget" to LedgerRowParams(Dense, TRANSACTION_OFF_BUDGET),
    "Dense split" to LedgerRowParams(Dense, TRANSACTION_SPLIT),
    "Dense split expanded" to LedgerRowParams(Dense, TRANSACTION_SPLIT, parts = Expanded),
    "Dense split pinned" to LedgerRowParams(Dense, TRANSACTION_SPLIT, parts = Pinned),
    "Dense unbalanced split" to LedgerRowParams(Dense, TRANSACTION_SPLIT_UNBALANCED),
    "Dense split child" to LedgerRowParams(Dense, TRANSACTION_SPLIT_CHILD),
  )
