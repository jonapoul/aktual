package aktual.budget.home.ui

import aktual.budget.home.vm.RecentCardState
import aktual.budget.home.vm.RecentCardState.Loaded
import aktual.budget.home.vm.RecentTransaction
import aktual.budget.home.vm.TransferDirection
import aktual.budget.model.Amount
import aktual.budget.model.TransactionId
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate

private val RowMinHeight = 56.dp

// Shows nothing when there are no transactions
/** Keep in sync with [ShimmerDatedRows] */
@Composable
internal fun RecentCard(
  state: RecentCardState,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  if (state == Empty) return

  HomeCard(modifier = modifier) {
    when (state) {
      Empty -> Unit
      Loading -> ShimmerDatedRows(SHIMMER_ROWS)
      Failed -> CardError(message = Strings.homeRecentFailed, onAction = onAction)
      is Loaded -> RecentContent(state, onAction)
    }
  }
}

@Composable
private fun RecentContent(
  state: Loaded,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    RecentHeader(onSeeAll = { onAction(OpenTransactions) })

    state.transactions.fastForEach { transaction ->
      RecentRow(
        transaction = transaction,
        onClick = { onAction(OpenTransaction(transaction.id)) },
      )
    }
  }
}

@Composable
private fun RecentHeader(onSeeAll: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = CardPadding),
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    CardTitle(modifier = Modifier.weight(1f), text = Strings.homeRecentTitle)

    CardLink(text = Strings.commonSeeAll, onClick = onSeeAll)
  }
}

@Composable
private fun RecentRow(
  transaction: RecentTransaction,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = RowMinHeight)
        .clickable(onClick = onClick)
        .padding(horizontal = CardPadding, vertical = Dimens.Medium),
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    DateBadge(transaction.date)

    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(Dimens.Small)) {
      val payee = transaction.payeeLabel()
      Text(
        text = payee ?: Strings.commonNoPayee,
        style = typography.bodyLarge,
        fontStyle = if (payee == null) Italic else null,
        color = if (payee == null) colors.textTertiary else Unspecified,
        maxLines = 1,
        overflow = Ellipsis,
      )

      Text(
        text = transaction.detail(),
        style = typography.bodySmall,
        color = if (transaction.needsCategory) colors.warningText else colors.textTertiary,
        maxLines = 1,
        overflow = Ellipsis,
      )
    }

    AmountText(
      amount = transaction.amount,
      style = typography.bodyLarge,
      color = if (transaction.amount > Zero) colors.numberPositive else colors.text,
    )
  }
}

@Composable
private fun RecentTransaction.payeeLabel(): String? =
  when (transfer) {
    To -> Strings.transactionsTransferTo(payee.orEmpty())
    From -> Strings.commonTransferFrom(payee.orEmpty())
    null -> payee?.takeIf { it.isNotBlank() } ?: Strings.transactionsSplitNoPayee.takeIf { isSplit }
  }

@Composable
private fun RecentTransaction.detail(): String {
  val category =
    when {
      isSplit -> Strings.transactionsSplit
      needsCategory -> Strings.transactionsNeedsCategory
      else -> category
    }
  return when {
    account == null -> category.orEmpty()
    category == null -> account.orEmpty()
    else -> Strings.homeRecentRowDetail(account.orEmpty(), category)
  }
}

private const val SHIMMER_ROWS = 5

@Preview
@Composable
private fun PreviewRecentCard(
  @PreviewParameter(RecentCardStateProvider::class) params: ColorParams<RecentCardState>,
) =
  PreviewWithColorParams(params) {
    RecentCard(modifier = Modifier.padding(Dimens.Huge), state = this, onAction = {})
  }

private class RecentCardStateProvider :
  ColorParamsProvider<RecentCardState>(PREVIEW_RECENT, Loading, Failed)

internal val PREVIEW_RECENT =
  Loaded(
    persistentListOf(
      recent("Corner Shop", "Current Account", "Groceries", day = 14, amount = -12.40),
      recent("Joint Account", "Current Account", null, day = 13, amount = -500.0, transfer = To),
      recent("Coffee Co.", "Credit Card", null, day = 12, amount = -3.20, needsCategory = true),
      recent("Supermarket", "Joint Account", null, day = 11, amount = -64.15, isSplit = true),
      recent(null, "Current Account", "Salary", day = 10, amount = 2_650.00),
    ),
  )

@Suppress("LongParameterList", "MagicNumber")
private fun recent(
  payee: String?,
  account: String,
  category: String?,
  day: Int,
  amount: Double,
  transfer: TransferDirection? = null,
  needsCategory: Boolean = false,
  isSplit: Boolean = false,
) =
  RecentTransaction(
    id = TransactionId("$payee-$day"),
    date = LocalDate(2026, 4, day),
    payee = payee,
    transfer = transfer,
    account = account,
    category = category,
    amount = Amount(amount),
    needsCategory = needsCategory,
    isSplit = isSplit,
  )
