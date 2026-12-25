package aktual.budget.transactions.ui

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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

private val HeaderHeight = 24.dp
private val ArrowSize = 10.dp

@Composable
internal fun LedgerHeader(modifier: Modifier = Modifier) {
  val dimens = LocalLedgerDimens.current
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(HeaderHeight)
        .background(colors.tableHeaderBackground)
        .padding(horizontal = dimens.rowEnd),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(dimens.contentGap),
  ) {
    LedgerHeaderText(Strings.commonDate, Date, Modifier.width(dimens.dateColumn))
    LedgerHeaderText(Strings.commonPayee, Payee, Modifier.weight(DenseColumns.PAYEE_WEIGHT))
    LedgerHeaderText(
      Strings.commonCategory,
      Category,
      Modifier.weight(DenseColumns.CATEGORY_WEIGHT),
    )
    LedgerHeaderText(
      text = Strings.commonAmount,
      modifier = Modifier.width(dimens.amountColumn),
      field = Amount,
      horizontalArrangement = Arrangement.End,
    )
    if (dimens.showBalance) {
      LedgerHeaderText(
        text = Strings.commonBalance,
        modifier = Modifier.width(dimens.balanceColumn),
        field = null,
        horizontalArrangement = Arrangement.End,
      )
    }
    if (dimens.isReconciling) Spacer(Modifier.width(DenseColumns.cleared))
  }
}

// With an arrow if the list is sorted by the column, pointing down for descending
@Composable
private fun LedgerHeaderText(
  text: String,
  field: TransactionSort.Field?,
  modifier: Modifier = Modifier,
  horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
) {
  val sort = LocalLedgerDimens.current.sort
  val isSorted = field == sort.field
  val color = if (isSorted && sort != Default) colors.accentText else colors.tableHeaderText
  Row(
    modifier = modifier,
    verticalAlignment = CenterVertically,
    horizontalArrangement = horizontalArrangement,
  ) {
    Text(
      modifier = Modifier.weight(1f, fill = false),
      text = text,
      fontSize = textSizes.extraSmall,
      fontWeight = SemiBold,
      color = color,
      overflow = Ellipsis,
      maxLines = 1,
    )
    if (isSorted) {
      // The sort bar says the order in words
      Icon(
        modifier = Modifier.padding(start = 2.dp).size(ArrowSize),
        imageVector =
          when (sort.direction) {
            Ascending -> AktualIcons.ArrowThickUp
            Descending -> AktualIcons.ArrowThickDown
          },
        contentDescription = null,
        tint = color,
      )
    }
  }
}

@Preview
@Composable
private fun PreviewLedgerHeader(
  @PreviewParameter(LedgerHeaderProvider::class) params: ColorParams<TransactionSort>,
) =
  PreviewWithColorParams(params) {
    WithLedgerDimens(Dense, showBalance = field == Date, sort = this) { LedgerHeader() }
  }

private class LedgerHeaderProvider :
  ColorParamsProvider<TransactionSort>(
    "Newest first" to TransactionSort.Default,
    "Payee" to TransactionSort(Payee),
    "Amount" to TransactionSort(Amount, Descending),
    "Notes" to TransactionSort(Notes),
  )
