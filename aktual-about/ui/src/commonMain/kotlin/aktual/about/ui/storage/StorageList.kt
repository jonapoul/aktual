package aktual.about.ui.storage

import aktual.about.vm.ManageStorageState
import aktual.core.icons.AktualIcons
import aktual.core.icons.Bolt
import aktual.core.icons.CheveronRight
import aktual.core.icons.Cog
import aktual.core.icons.FileDouble
import aktual.core.icons.Trash
import aktual.core.icons.Wallet
import aktual.core.icons.material.Description
import aktual.core.icons.material.MaterialIcons
import aktual.core.l10n.Strings
import aktual.core.model.Bytes
import aktual.core.model.Percent
import aktual.core.model.bytes
import aktual.core.model.percent
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSpacing
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.RowShape
import aktual.core.ui.SwipeAction
import aktual.core.ui.SwipeToReveal
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.normalButton
import aktual.core.ui.scrollbar
import aktual.core.ui.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.Bottom
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun StorageList(
  state: ManageStorageState.Loaded,
  storageColors: StorageColors,
  listState: LazyListState,
  canOpenLogs: Boolean,
  onAction: OnAction<ManageStorageAction>,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
) {
  val swipe = remember { OpenRowState() }

  LazyColumn(
    modifier = modifier.scrollbar(listState, contentPadding),
    state = listState,
    contentPadding = contentPadding,
    verticalArrangement = spacedBy(Dimens.Large),
  ) {
    budgetItems(state, storageColors, swipe, onAction)
    appDataItems(state, storageColors, swipe, canOpenLogs, onAction)

    item {
      Text(
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.Large),
        text = Strings.storageSwipeHint,
        style = typography.labelMedium,
        color = colors.textSecondary,
        textAlign = Center,
      )
    }

    item { BottomSpacing() }
  }
}

/** Only one row may be swiped open at a time. */
@Stable
private class OpenRowState {
  private var openKey by mutableStateOf<String?>(null)

  fun isOpen(key: String) = openKey == key

  fun onOpenChange(key: String) = { open: Boolean ->
    openKey =
      when {
        open -> key
        openKey == key -> null
        else -> openKey
      }
  }
}

private fun LazyListScope.budgetItems(
  state: ManageStorageState.Loaded,
  storageColors: StorageColors,
  swipe: OpenRowState,
  onAction: OnAction<ManageStorageAction>,
) {
  item {
    val total = state.budgets.sumOf { it.size.numBytes }.bytes
    SectionHeader(Strings.storageBudgets, total)
  }

  if (state.budgets.isEmpty()) {
    item {
      Text(
        modifier = Modifier.padding(horizontal = Dimens.Medium),
        text = Strings.storageNoBudgets,
        style = typography.bodyMedium,
        color = colors.textTertiary,
      )
    }
  }

  itemsIndexed(state.budgets, key = { _, budget -> budget.id.value }) { index, budget ->
    SwipeableStorageRow(
      modifier = Modifier.animateItem(),
      actionText = Strings.storageConfirmDelete,
      isOpen = swipe.isOpen(budget.id.value),
      onOpenChange = swipe.onOpenChange(budget.id.value),
      onSwipeAction = { onAction(RequestClearBudget(budget.id, budget.name)) },
    ) {
      StorageRow(
        icon = AktualIcons.Wallet,
        color = storageColors.budgets[index],
        name = budget.name,
        size = budget.size,
        total = state.totalSize,
      )
    }
  }
}

private fun LazyListScope.appDataItems(
  state: ManageStorageState.Loaded,
  storageColors: StorageColors,
  swipe: OpenRowState,
  canOpenLogs: Boolean,
  onAction: OnAction<ManageStorageAction>,
) {
  item {
    val total =
      with(state) {
          logsSize.numBytes + cacheSize.numBytes + preferencesSize.numBytes + otherSize.numBytes
        }
        .bytes
    SectionHeader(Strings.storageAppData, total, Modifier.padding(top = Dimens.Huge))
  }

  item(key = KEY_LOGS) {
    val openLogs = { onAction(OpenLogs) }
    SwipeableStorageRow(
      actionText = Strings.storageConfirmClear,
      isOpen = swipe.isOpen(KEY_LOGS),
      onOpenChange = swipe.onOpenChange(KEY_LOGS),
      onSwipeAction = { onAction(RequestClearLogs) },
    ) {
      StorageRow(
        icon = MaterialIcons.Description,
        color = storageColors.logs,
        name = Strings.storageLogs,
        size = state.logsSize,
        total = state.totalSize,
        onClick = openLogs.takeIf { canOpenLogs },
      )
    }
  }

  item(key = KEY_CACHE) {
    SwipeableStorageRow(
      actionText = Strings.storageConfirmClear,
      isOpen = swipe.isOpen(KEY_CACHE),
      onOpenChange = swipe.onOpenChange(KEY_CACHE),
      onSwipeAction = { onAction(RequestClearCache) },
    ) {
      StorageRow(
        icon = AktualIcons.Bolt,
        color = storageColors.cache,
        name = Strings.storageCache,
        size = state.cacheSize,
        total = state.totalSize,
      )
    }
  }

  item(key = KEY_PREFERENCES) {
    SwipeableStorageRow(
      actionText = Strings.storageConfirmClear,
      isOpen = swipe.isOpen(KEY_PREFERENCES),
      onOpenChange = swipe.onOpenChange(KEY_PREFERENCES),
      onSwipeAction = { onAction(RequestClearPreferences) },
    ) {
      StorageRow(
        icon = AktualIcons.Cog,
        color = storageColors.preferences,
        name = Strings.storagePreferences,
        size = state.preferencesSize,
        total = state.totalSize,
      )
    }
  }

  // Nothing sensible to clear, so this one doesn't swipe
  item(key = KEY_OTHER) {
    StorageRow(
      icon = AktualIcons.FileDouble,
      color = storageColors.other,
      name = Strings.storageOther,
      size = state.otherSize,
      total = state.totalSize,
    )
  }
}

@Composable
private fun SectionHeader(text: String, total: Bytes, modifier: Modifier = Modifier) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(start = Dimens.Medium, end = Dimens.Large, top = Dimens.Large),
    verticalAlignment = Bottom,
  ) {
    Text(
      modifier = Modifier.weight(1f),
      text = text,
      style = typography.titleMedium,
      fontWeight = SemiBold,
      color = colors.text,
    )
    Text(
      text = total.toString(),
      style = typography.labelMedium.tabular(),
      color = colors.textSecondary,
    )
  }

@Composable
private fun SwipeableStorageRow(
  actionText: String,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onSwipeAction: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val background = colors.errorText
  SwipeToReveal(
    actions =
      persistentListOf(
        SwipeAction(
          text = actionText,
          icon = AktualIcons.Trash,
          background = background,
          foreground = background.contrastingTextColor(),
          onClick = {
            onOpenChange(false)
            onSwipeAction()
          },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) {
    content()
  }
}

@Composable
private fun StorageRow(
  icon: ImageVector,
  color: Color,
  name: String,
  size: Bytes,
  total: Bytes,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .normalButton(colors, RowShape)
        .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
        .padding(start = Dimens.VeryLarge, end = Dimens.Large),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
  ) {
    Box(
      modifier =
        Modifier.size(40.dp).background(color.copy(alpha = TILE_ALPHA), RoundedCornerShape(8.dp)),
      contentAlignment = Center,
    ) {
      Icon(
        modifier = Modifier.size(22.dp),
        imageVector = icon,
        contentDescription = null,
        tint = color,
      )
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(2.dp)) {
      Text(
        text = name,
        style = typography.bodyLarge,
        color = colors.tableText,
        maxLines = 1,
        overflow = Ellipsis,
      )
      Text(
        text = shareText(size, total),
        style = typography.labelMedium,
        color = colors.textSecondary,
      )
    }

    Text(
      text = size.toString(),
      style = typography.labelMedium.tabular(),
      color = colors.textSecondary,
    )

    if (onClick == null) {
      Spacer(Modifier.size(24.dp))
    } else {
      Icon(
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
        tint = colors.textTertiary,
      )
    }
  }

@Composable
private fun shareText(size: Bytes, total: Bytes): String {
  val share = Percent(numerator = size.numBytes, denominator = total.numBytes)
  return when {
    size.numBytes == 0L -> Strings.storageEmpty
    share < 1.percent -> Strings.storageShare("<1%")
    else -> Strings.storageShare(share.toString())
  }
}

private const val TILE_ALPHA = 0.15f
private const val KEY_LOGS = "logs"
private const val KEY_CACHE = "cache"
private const val KEY_PREFERENCES = "preferences"
private const val KEY_OTHER = "other"
