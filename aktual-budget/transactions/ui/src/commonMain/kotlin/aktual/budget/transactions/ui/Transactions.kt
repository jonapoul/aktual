package aktual.budget.transactions.ui

import aktual.budget.model.TransactionId
import aktual.budget.model.TransactionsDensity
import aktual.budget.transactions.vm.Transaction
import aktual.core.icons.AktualIcons
import aktual.core.icons.Refresh
import aktual.core.icons.Trash
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.ReceiptLong
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.SearchMessage
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.scrollbar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.Flow

@Composable
internal fun Transactions(
  listState: LazyListState,
  pagingItems: LazyPagingItems<Transaction>,
  contentPadding: PaddingValues,
  toggledSplits: ImmutableSet<TransactionId>,
  splitsPinnedOpen: Boolean,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
  expandSplits: Boolean = false,
  isSearched: Boolean = false,
) {
  val refresh = pagingItems.loadState.refresh
  when {
    pagingItems.itemCount > 0 -> {
      TransactionsFilled(
        listState = listState,
        pagingItems = pagingItems,
        modifier = modifier,
        contentPadding = contentPadding,
        splits = SplitsState(toggledSplits, expandSplits, splitsPinnedOpen),
        onAction = onAction,
      )
    }

    refresh is LoadState.Error -> {
      FailureScreen(
        modifier = modifier,
        title = Strings.transactionsLoadFailed,
        reason = refresh.error.message,
        action =
          FailureAction(
            text = { Strings.commonRetry },
            icon = AktualIcons.Refresh,
            onClick = pagingItems::retry,
          ),
      )
    }

    refresh is Loading -> TransactionsLoading(contentPadding, modifier)

    else -> TransactionsEmpty(contentPadding, isSearched, modifier)
  }
}

@Composable
private fun TransactionsLoading(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
  val density = LocalLedgerDimens.current.density
  Column(modifier = modifier.fillMaxSize()) {
    VerticalSpacer(contentPadding.calculateTopPadding())

    Column(modifier = Modifier.fillMaxWidth().background(colors.background)) {
      repeat(times = NUM_SHIMMER_ROWS) { index ->
        if (index > 0 && (shimmerShowsDate(index) || density == Dense)) HorizontalDivider()
        LedgerShimmerRow(index)
      }
    }

    BottomSpacing()
  }
}

private const val NUM_SHIMMER_ROWS = 30

@Composable
private fun TransactionsEmpty(
  contentPadding: PaddingValues,
  isSearched: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    VerticalSpacer(contentPadding.calculateTopPadding())

    if (isSearched) {
      SearchMessage(modifier = Modifier.weight(1f), text = Strings.transactionsNoMatches)
      BottomSpacing()
    } else {
      FailureScreen(
        modifier = Modifier.weight(1f),
        title = Strings.transactionsEmpty,
        reason = null,
        icon = MaterialIcons.ReceiptLong,
        tone = Neutral,
        action = null,
      )
    }
  }
}

@Composable
private fun TransactionsFilled(
  listState: LazyListState,
  pagingItems: LazyPagingItems<Transaction>,
  contentPadding: PaddingValues,
  splits: SplitsState,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  // Read once here rather than in every row
  val dimens = LocalLedgerDimens.current
  val tags = LocalTagLabels.current
  val density = dimens.density
  // Only one row's delete action shows at a time
  var openId by remember { mutableStateOf<TransactionId?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize().scrollbar(listState, contentPadding),
    state = listState,
  ) {
    item { VerticalSpacer(contentPadding.calculateTopPadding()) }

    items(
      count = pagingItems.itemCount,
      key = pagingItems.itemKey { it.id.toString() },
      contentType = pagingItems.itemContentType { if (it.children.isEmpty()) "row" else "split" },
    ) { index ->
      val transaction = pagingItems[index]
      if (transaction != null) {
        val previous = if (index > 0) pagingItems.peek(index - 1) else null
        val summary = transaction.sectionSummary()
        val isNewSection = previous != null && previous.sectionSummary() != summary
        val showDate = !dimens.isDateOrder || previous?.date != transaction.date
        // Payees often have a single row each, so a line divides them instead
        val isByPayee = dimens.sort.field == Payee
        val showLine = if (isByPayee) isNewSection else showDate

        val background = dimens.rowBackground(index)

        Column(modifier = Modifier.fillMaxWidth().animateItem().background(background)) {
          // A hairline between days or payees, or between every row in other orders and when dense
          if (index > 0 && (showLine || density == Dense)) {
            HorizontalDivider()
          }

          // The first section is already pinned under the top bar
          if (isNewSection && !isByPayee) SectionHeader(summary, dimens.sort.field)

          val parts = splits.partsOf(transaction.id)
          val onToggleSplit = { onAction(Action.ToggleSplit(transaction.id)) }
          val onOpen = { onAction(Action.OpenTransaction(transaction.id)) }
          val onToggleCleared = {
            onAction(
              Action.ToggleCleared(transaction.id, transaction.cleared, transaction.reconciled),
            )
          }

          // Derived, so opening one row doesn't recompose all the others
          val isOpen by remember(transaction.id) { derivedStateOf { openId == transaction.id } }

          DeletableRow(
            name = transaction.payeeLabel(),
            // Too short for a button
            openOnLongPress = density == Dense,
            isOpen = isOpen,
            onOpenChange = { open ->
              openId =
                when {
                  open -> transaction.id
                  openId == transaction.id -> null
                  else -> openId
                }
            },
            background = background,
            onDelete = {
              openId = null
              onAction(Action.DeleteTransaction(transaction.id, transaction.reconciled))
            },
          ) { menuButton ->
            when (density) {
              Comfortable,
              Compact ->
                LedgerRow(
                  transaction = transaction,
                  showDate = showDate,
                  dimens = dimens,
                  tags = tags,
                  parts = parts,
                  onToggleSplit = onToggleSplit,
                  onOpen = onOpen,
                  onTagClick = { id -> onAction(Action.OpenTag(id)) },
                  onToggleClearedState = onToggleCleared,
                  menuButton = menuButton,
                )
              Dense ->
                LedgerTableRow(
                  transaction = transaction,
                  dimens = dimens,
                  parts = parts,
                  onToggleSplit = onToggleSplit,
                  onOpen = onOpen,
                  onToggleClearedState = onToggleCleared,
                )
            }
          }

          if (transaction.children.isNotEmpty()) {
            AnimatedVisibility(visible = parts != Collapsed) {
              SplitChildren(
                parent = transaction,
                dimens = dimens,
                onOpen = { id -> onAction(Action.OpenTransaction(id)) },
              )
            }
          }
        }
      }
    }

    item {
      // Room to scroll the last transaction out from under the add button
      VerticalSpacer(FabClearance)
      BottomSpacing()
    }
  }
}

@Composable
@ReadOnlyComposable
private fun LedgerDimens.rowBackground(index: Int): Color =
  if (shadeRows && index % 2 == 1) colors.tableRowBackgroundAlternate else colors.background

@Composable
private fun DeletableRow(
  name: String?,
  openOnLongPress: Boolean,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  background: Color,
  onDelete: () -> Unit,
  content: @Composable (menuButton: @Composable () -> Unit) -> Unit,
) {
  val deleteBackground = colors.errorText
  val text = Strings.commonDelete
  val fgColor = deleteBackground.contrastingTextColor()
  val actions =
    remember(text, deleteBackground, onDelete) {
      persistentListOf(
        RowAction(
          text = text,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = fgColor,
          isDestructive = true,
          onClick = onDelete,
        ),
      )
    }
  RowActionsBox(
    name = name,
    actions = actions,
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    shape = RectangleShape,
    openOnLongPress = openOnLongPress,
  ) { menuButton ->
    Box(modifier = Modifier.background(background)) { content(menuButton) }
  }
}

// toggled holds the splits flipped away from expandByDefault
@Immutable
private data class SplitsState(
  val toggled: ImmutableSet<TransactionId>,
  val expandByDefault: Boolean,
  val pinnedOpen: Boolean,
)

private fun SplitsState.partsOf(id: TransactionId): SplitParts =
  when {
    pinnedOpen -> Pinned
    id in toggled != expandByDefault -> Expanded
    else -> Collapsed
  }

@PortraitPreview
@Composable
private fun PreviewTransactions(
  @PreviewParameter(TransactionsProvider::class) params: ColorParams<TransactionsParams>,
) =
  PreviewWithColorParams(params) {
    WithLedgerDimens(density) {
      Transactions(
        listState = rememberLazyListState(),
        pagingItems = pagingData.collectAsLazyPagingItems(),
        contentPadding = Zero,
        toggledSplits = persistentSetOf(TRANSACTION_SPLIT.id),
        splitsPinnedOpen = false,
        isSearched = isSearched,
        onAction = {},
      )
    }
  }

private data class TransactionsParams(
  val density: TransactionsDensity,
  val pagingData: Flow<PagingData<Transaction>> = previewPagingData(PREVIEW_TRANSACTIONS),
  val isSearched: Boolean = false,
)

private class TransactionsProvider :
  ColorParamsProvider<TransactionsParams>(
    "Comfortable" to TransactionsParams(Comfortable),
    "Compact" to TransactionsParams(Compact),
    "Dense" to TransactionsParams(Dense),
    "Comfortable loading" to
      TransactionsParams(Comfortable, emptyPreviewPagingData(loading = true)),
    "Compact loading" to TransactionsParams(Compact, emptyPreviewPagingData(loading = true)),
    "Dense loading" to TransactionsParams(Dense, emptyPreviewPagingData(loading = true)),
    "Compact empty" to TransactionsParams(Compact, emptyPreviewPagingData(loading = false)),
    "Dense empty" to TransactionsParams(Dense, emptyPreviewPagingData(loading = false)),
    "Compact no results" to
      TransactionsParams(Compact, emptyPreviewPagingData(loading = false), isSearched = true),
  )
