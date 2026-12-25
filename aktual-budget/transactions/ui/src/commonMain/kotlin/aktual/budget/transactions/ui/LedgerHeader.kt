package aktual.budget.transactions.ui

import aktual.budget.model.SortDirection
import aktual.budget.model.TransactionSort
import aktual.core.icons.AktualIcons
import aktual.core.icons.ArrowThickDown
import aktual.core.icons.ArrowThickUp
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.isCompactWidth
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

private val HeaderHeight = 24.dp
private val ArrowSize = 10.dp
private const val HOVER_ALPHA = 0.65f

// Picking a column sorts by it, or turns its order around. Too small to tap on a phone, which has
// the sort bar instead
@Composable
internal fun LedgerHeader(onSort: (TransactionSort) -> Unit, modifier: Modifier = Modifier) {
  val dimens = LocalLedgerDimens.current
  val onSortColumn = onSort.takeUnless { isCompactWidth() }
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(if (onSortColumn == null) HeaderHeight else SortableHeaderHeight)
        .background(colors.tableHeaderBackground)
        .padding(horizontal = dimens.rowEnd),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(dimens.contentGap),
  ) {
    ColumnHeader(Strings.commonDate, Date, onSortColumn, Modifier.width(dimens.dateColumn))
    ColumnHeader(
      Strings.commonPayee,
      Payee,
      onSortColumn,
      Modifier.weight(DenseColumns.PAYEE_WEIGHT),
    )
    ColumnHeader(
      Strings.commonCategory,
      Category,
      onSortColumn,
      Modifier.weight(DenseColumns.CATEGORY_WEIGHT),
    )
    ColumnHeader(
      text = Strings.commonAmount,
      field = Amount,
      onSort = onSortColumn,
      modifier = Modifier.width(dimens.amountColumn),
      alignEnd = true,
    )
    if (dimens.showBalance) {
      HeaderText(
        modifier = Modifier.width(dimens.balanceColumn),
        text = Strings.commonBalance,
        color = colors.tableHeaderText,
        textAlign = End,
      )
    }
    if (dimens.isReconciling) Spacer(Modifier.width(DenseColumns.cleared))
  }
}

// Has an arrow if the list is sorted by it, pointing down for descending. Others show the arrow
// they'd get while hovered
@Composable
private fun ColumnHeader(
  text: String,
  field: TransactionSort.Field,
  onSort: ((TransactionSort) -> Unit)?,
  modifier: Modifier = Modifier,
  alignEnd: Boolean = false,
) {
  val sort = LocalLedgerDimens.current.sort
  val isSorted = field == sort.field
  val color = if (isSorted && sort != Default) colors.accentText else colors.tableHeaderText
  val next = sort.pickColumn(field)
  val interactionSource = remember { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val arrow: @Composable () -> Unit = {
    if (isSorted) {
      SortArrow(sort.direction, color)
    } else if (onSort != null && isHovered) {
      SortArrow(next.direction, color.copy(alpha = HOVER_ALPHA))
    }
  }

  Row(
    modifier =
      if (onSort == null) {
        modifier
      } else {
        modifier
          .fillMaxHeight()
          .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClickLabel = next.label(),
            role = Button,
            onClick = { onSort(next) },
          )
      },
    verticalAlignment = CenterVertically,
    horizontalArrangement =
      Arrangement.spacedBy(2.dp, if (alignEnd) Alignment.End else Alignment.Start),
  ) {
    // On the inner side, so the text stays in line with the amounts under it
    if (alignEnd) arrow()
    HeaderText(modifier = Modifier.weight(1f, fill = false), text = text, color = color)
    if (!alignEnd) arrow()
  }
}

@Composable
private fun HeaderText(
  text: String,
  color: Color,
  modifier: Modifier = Modifier,
  textAlign: TextAlign = Start,
) =
  Text(
    modifier = modifier,
    text = text,
    textAlign = textAlign,
    fontSize = textSizes.extraSmall,
    fontWeight = SemiBold,
    color = color,
    overflow = Ellipsis,
    maxLines = 1,
  )

// The sort bar says the order in words
@Composable
private fun SortArrow(direction: SortDirection, tint: Color) =
  Icon(
    modifier = Modifier.size(ArrowSize),
    imageVector =
      when (direction) {
        Ascending -> AktualIcons.ArrowThickUp
        Descending -> AktualIcons.ArrowThickDown
      },
    contentDescription = null,
    tint = tint,
  )

@Preview
@Composable
private fun PreviewLedgerHeader(
  @PreviewParameter(LedgerHeaderProvider::class) params: ColorParams<TransactionSort>,
) =
  PreviewWithColorParams(params) {
    WithLedgerDimens(Dense, showBalance = field == Date, sort = this) { LedgerHeader(onSort = {}) }
  }

private class LedgerHeaderProvider :
  ColorParamsProvider<TransactionSort>(
    "Newest first" to TransactionSort.Default,
    "Payee" to TransactionSort(Payee),
    "Amount" to TransactionSort(Amount, Descending),
    "Notes" to TransactionSort(Notes),
  )
