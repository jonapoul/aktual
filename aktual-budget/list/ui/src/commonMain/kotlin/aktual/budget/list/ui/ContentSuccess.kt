package aktual.budget.list.ui

import aktual.budget.list.vm.otherOwner
import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.directoryId
import aktual.core.model.UserId
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.LocalBottomSpacing
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.scrollbar
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun ContentSuccess(
  budgets: ImmutableList<Budget>,
  currentUserId: UserId?,
  onClickOpen: (Budget) -> Unit,
  onClickDelete: (Budget) -> Unit,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = Zero,
  listState: LazyListState = rememberLazyListState(),
) {
  // Only one row can be swiped open at a time
  var openBudgetId by remember { mutableStateOf<BudgetId?>(null) }

  LazyColumn(
    modifier = modifier.scrollbar(listState, contentPadding),
    state = listState,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    items(budgets, key = { it.directoryId.value }) { budget ->
      BudgetListItem(
        modifier = Modifier.animateItem(),
        budget = budget,
        owner = budget.otherOwner(currentUserId),
        isOpen = openBudgetId == budget.directoryId,
        onOpenChange = { open ->
          openBudgetId =
            when {
              open -> budget.directoryId
              openBudgetId == budget.directoryId -> null
              else -> openBudgetId
            }
        },
        onClickOpen = { onClickOpen(budget) },
        onClickDelete = { onClickDelete(budget) },
      )
    }

    item { BottomSpacing(height = LocalBottomSpacing.current + FabClearance) }
  }
}

@PortraitPreview
@Composable
private fun PreviewContentSuccess(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ContentSuccess(
      modifier = Modifier.background(colors.backgroundPage),
      budgets = persistentListOf(PreviewBudgetSynced, PreviewBudgetSynced, PreviewBudgetSynced),
      currentUserId = null,
      onClickOpen = {},
      onClickDelete = {},
    )
  }
