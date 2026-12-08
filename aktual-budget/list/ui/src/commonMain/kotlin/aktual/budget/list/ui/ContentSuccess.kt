package aktual.budget.list.ui

import aktual.budget.list.vm.ListBudgetsState
import aktual.budget.list.vm.otherOwner
import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.directoryId
import aktual.core.icons.AktualIcons
import aktual.core.icons.Refresh
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.l10n.Strings
import aktual.core.model.UserId
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.LocalBottomSpacing
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.SearchMessage
import aktual.core.ui.SectionLabel
import aktual.core.ui.WarningBanner
import aktual.core.ui.scrollbar
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun ContentSuccess(
  state: ListBudgetsState.Success,
  serverName: String,
  userName: String?,
  currentUserId: UserId?,
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = Zero,
  listState: LazyListState = rememberLazyListState(),
) {
  // Only one row can be swiped open at a time
  var openBudgetId by remember { mutableStateOf<BudgetId?>(null) }
  val onOpenChange = { budget: Budget, open: Boolean ->
    openBudgetId =
      when {
        open -> budget.directoryId
        openBudgetId == budget.directoryId -> null
        else -> openBudgetId
      }
  }

  val deviceTitle = Strings.listBudgetsSectionDevice
  val serverTitle = Strings.listBudgetsSectionServer
  val noResultsText = Strings.listBudgetsSearchNoResults(state.query)

  LazyColumn(
    modifier = modifier.scrollbar(listState, contentPadding),
    state = listState,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
  ) {
    item(key = "account") {
      AccountChip(serverName = serverName, userName = userName, onAction = onAction)
    }

    if (state.isOffline) {
      item(key = "offline") { OfflineBanner(serverName = serverName, onAction = onAction) }
    }

    state.lastOpened?.let { budget ->
      item(key = "lastOpened") {
        LastOpenedCard(
          modifier = Modifier.animateItem(),
          budget = budget,
          owner = budget.otherOwner(currentUserId),
          onAction = onAction,
        )
      }
    }

    val sectionArgs = SectionArgs(state.query, currentUserId, openBudgetId, onOpenChange, onAction)
    section(deviceTitle, state.onDevice, sectionArgs)
    section(serverTitle, state.onServer, sectionArgs)

    if (state.query.isNotEmpty() && state.onDevice.isEmpty() && state.onServer.isEmpty()) {
      item(key = "noResults") {
        SearchMessage(
          icon = MaterialIcons.SearchOff,
          text = noResultsText,
        )
      }
    }

    if (state.isOffline) {
      item(key = "offlineFooter") {
        Text(
          modifier = Modifier.padding(horizontal = 4.dp, vertical = Dimens.Large),
          text = Strings.listBudgetsOfflineFooter,
          style = typography.bodySmall,
          color = colors.pageTextLight,
        )
      }
    }

    item { BottomSpacing(height = LocalBottomSpacing.current + FabClearance) }
  }
}

private data class SectionArgs(
  val query: String,
  val currentUserId: UserId?,
  val openBudgetId: BudgetId?,
  val onOpenChange: (Budget, Boolean) -> Unit,
  val onAction: OnAction<ListBudgetsAction>,
)

private fun LazyListScope.section(
  title: String,
  budgets: ImmutableList<Budget>,
  args: SectionArgs,
) {
  if (budgets.isEmpty()) return

  item(key = "section-$title") {
    SectionHeader(modifier = Modifier.animateItem(), title = title, count = budgets.size)
  }

  items(budgets, key = { it.directoryId.value }) { budget ->
    BudgetListItem(
      modifier = Modifier.animateItem(),
      budget = budget,
      owner = budget.otherOwner(args.currentUserId),
      query = args.query,
      isOpen = args.openBudgetId == budget.directoryId,
      onOpenChange = { open -> args.onOpenChange(budget, open) },
      onAction = args.onAction,
    )
  }
}

@Composable
private fun SectionHeader(title: String, count: Int, modifier: Modifier = Modifier) =
  Row(
    modifier = modifier.fillMaxWidth().padding(top = Dimens.Large),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    SectionLabel(text = title)
    Text(
      modifier = Modifier.padding(end = 4.dp),
      text = count.toString(),
      style = typography.labelMedium,
      color = colors.tableHeaderText,
    )
  }

@Composable
private fun OfflineBanner(serverName: String, onAction: OnAction<ListBudgetsAction>) =
  WarningBanner(
    text = Strings.listBudgetsOfflineTitle(serverName),
    icon = null,
    onClick = { onAction(Reload) },
    onClickIcon = AktualIcons.Refresh,
    onClickLabel = Strings.commonRetry,
    extra = { Text(text = Strings.listBudgetsOfflineMessage, style = typography.bodySmall) },
  )

@PortraitPreview
@Composable
private fun PreviewContentSuccess(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ContentSuccess(
      modifier = Modifier.background(colors.backgroundPage),
      state = PreviewSuccessState,
      serverName = "budget.example.com",
      userName = "Jon",
      currentUserId = null,
      onAction = {},
    )
  }

@PortraitPreview
@Composable
private fun PreviewContentOffline(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ContentSuccess(
      modifier = Modifier.background(colors.backgroundPage),
      state = PreviewSuccessState.copy(onServer = persistentListOf(), isOffline = true),
      serverName = "budget.example.com",
      userName = null,
      currentUserId = null,
      onAction = {},
    )
  }

internal val PreviewSuccessState =
  ListBudgetsState.Success(
    budgets =
      listOf(
          PreviewBudgetSynced,
          PreviewBudgetLocal,
          PreviewBudgetDetached,
          PreviewBudgetBroken,
          PreviewBudgetRemote,
          PreviewBudgetNeedsKey,
        )
        .toImmutableList(),
    onDevice = persistentListOf(PreviewBudgetLocal, PreviewBudgetDetached, PreviewBudgetBroken),
    onServer = persistentListOf(PreviewBudgetRemote, PreviewBudgetNeedsKey),
    lastOpened = PreviewBudgetSynced,
  )
