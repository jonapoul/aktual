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
import aktual.core.icons.material.SwapHoriz
import aktual.core.l10n.Strings
import aktual.core.model.Bytes
import aktual.core.model.Percent
import aktual.core.model.bytes
import aktual.core.model.percent
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSpacing
import aktual.core.ui.Dimens
import aktual.core.ui.LocalRowActions
import aktual.core.ui.OnAction
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.RowShape
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.normalButton
import aktual.core.ui.scrollbar
import aktual.core.ui.tabular
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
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
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.persistentListOf

/** Keep in sync with [ShimmerStorageList] */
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
        text =
          when (LocalRowActions.current) {
            Swipe -> Strings.storageSwipeHint
            Menu -> Strings.storageMenuHint
          },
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
    SectionHeader(Strings.commonBudgets, total)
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
      name = budget.name,
      modifier = Modifier.animateItem(),
      actionText = Strings.commonDelete,
      isOpen = swipe.isOpen(budget.id.value),
      onOpenChange = swipe.onOpenChange(budget.id.value),
      onSwipeAction = { onAction(RequestClearBudget(budget.id, budget.name)) },
    ) { menuButton ->
      StorageRow(
        icon = AktualIcons.Wallet,
        color = storageColors.budgets[index],
        name = budget.name,
        size = budget.size,
        total = state.totalSize,
        menuButton = menuButton,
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
          logsSize.numBytes +
            apiLogSize.numBytes +
            cacheSize.numBytes +
            preferencesSize.numBytes +
            otherSize.numBytes
        }
        .bytes
    SectionHeader(Strings.storageAppData, total, Modifier.padding(top = Dimens.Huge))
  }

  item(key = KEY_LOGS) {
    val openLogs = { onAction(OpenLogs) }
    SwipeableStorageRow(
      name = Strings.commonLogs,
      actionText = Strings.commonClear,
      isOpen = swipe.isOpen(KEY_LOGS),
      onOpenChange = swipe.onOpenChange(KEY_LOGS),
      onSwipeAction = { onAction(RequestClearLogs) },
    ) { menuButton ->
      StorageRow(
        icon = MaterialIcons.Description,
        color = storageColors.logs,
        name = Strings.commonLogs,
        size = state.logsSize,
        total = state.totalSize,
        onClick = openLogs.takeIf { canOpenLogs },
        menuButton = menuButton,
      )
    }
  }

  item(key = KEY_API_LOG) {
    SwipeableStorageRow(
      name = Strings.storageApiCalls,
      actionText = Strings.commonClear,
      isOpen = swipe.isOpen(KEY_API_LOG),
      onOpenChange = swipe.onOpenChange(KEY_API_LOG),
      onSwipeAction = { onAction(RequestClearApiLog) },
    ) { menuButton ->
      StorageRow(
        icon = MaterialIcons.SwapHoriz,
        color = storageColors.apiLog,
        name = Strings.storageApiCalls,
        size = state.apiLogSize,
        total = state.totalSize,
        menuButton = menuButton,
      )
    }
  }

  item(key = KEY_CACHE) {
    SwipeableStorageRow(
      name = Strings.storageCache,
      actionText = Strings.commonClear,
      isOpen = swipe.isOpen(KEY_CACHE),
      onOpenChange = swipe.onOpenChange(KEY_CACHE),
      onSwipeAction = { onAction(RequestClearCache) },
    ) { menuButton ->
      StorageRow(
        icon = AktualIcons.Bolt,
        color = storageColors.cache,
        name = Strings.storageCache,
        size = state.cacheSize,
        total = state.totalSize,
        menuButton = menuButton,
      )
    }
  }

  item(key = KEY_PREFERENCES) {
    SwipeableStorageRow(
      name = Strings.storagePreferences,
      actionText = Strings.commonClear,
      isOpen = swipe.isOpen(KEY_PREFERENCES),
      onOpenChange = swipe.onOpenChange(KEY_PREFERENCES),
      onSwipeAction = { onAction(RequestClearPreferences) },
    ) { menuButton ->
      StorageRow(
        icon = AktualIcons.Cog,
        color = storageColors.preferences,
        name = Strings.storagePreferences,
        size = state.preferencesSize,
        total = state.totalSize,
        menuButton = menuButton,
      )
    }
  }

  // Nothing sensible to clear, so this one doesn't swipe
  item(key = KEY_OTHER) {
    StorageRow(
      icon = AktualIcons.FileDouble,
      color = storageColors.other,
      name = Strings.commonOther,
      size = state.otherSize,
      total = state.totalSize,
    )
  }
}

/** Keep in sync with [ShimmerSectionHeader] */
@Composable
private fun SectionHeader(text: String, total: Bytes, modifier: Modifier = Modifier) =
  Row(
    modifier = modifier.sectionHeader(),
    verticalAlignment = Bottom,
  ) {
    Text(
      modifier = Modifier.weight(1f),
      text = text,
      style = SectionTitleStyle,
      color = colors.text,
    )
    Text(text = total.toString(), style = SectionTotalStyle, color = colors.textSecondary)
  }

private fun Modifier.sectionHeader() =
  fillMaxWidth().padding(start = Dimens.Medium, end = Dimens.Large, top = Dimens.Large)

private val SectionTitleStyle
  @Composable @ReadOnlyComposable get() = typography.titleMedium.copy(fontWeight = SemiBold)

private val SectionTotalStyle
  @Composable @ReadOnlyComposable get() = typography.labelMedium.tabular()

@Composable
private fun SwipeableStorageRow(
  name: String,
  actionText: String,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onSwipeAction: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable (menuButton: @Composable () -> Unit) -> Unit,
) {
  val background = colors.errorText
  RowActionsBox(
    name = name,
    actions =
      persistentListOf(
        RowAction(
          text = actionText,
          icon = AktualIcons.Trash,
          background = background,
          foreground = background.contrastingTextColor(),
          isDestructive = true,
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
  ) { menuButton ->
    content(menuButton)
  }
}

/** Keep in sync with [ShimmerStorageRow] */
@Composable
private fun StorageRow(
  icon: ImageVector,
  color: Color,
  name: String,
  size: Bytes,
  total: Bytes,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  menuButton: @Composable () -> Unit = { RowMenuButtonSpacer() },
) =
  Row(
    modifier = modifier.storageRow(colors, onClick),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
  ) {
    Box(
      modifier = Modifier.size(TileSize).background(color.copy(alpha = TILE_ALPHA), TileShape),
      contentAlignment = Center,
    ) {
      Icon(
        modifier = Modifier.size(20.dp),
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
      Spacer(Modifier.size(TrailingIconSize))
    } else {
      Icon(
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
        tint = colors.textTertiary,
      )
    }

    menuButton()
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

private fun Modifier.storageRow(colors: Colors, onClick: (() -> Unit)? = null) =
  fillMaxWidth()
    .heightIn(min = RowMinHeight)
    .normalButton(colors, RowShape)
    .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
    .padding(start = Dimens.VeryLarge, end = Dimens.Large)

/** Keep in sync with [StorageList] */
@Composable
internal fun ShimmerStorageList(shimmer: Shimmer, modifier: Modifier = Modifier) =
  Column(modifier = modifier.fillMaxSize(), verticalArrangement = spacedBy(Dimens.Large)) {
    ShimmerSectionHeader(shimmer)
    repeat(times = SHIMMER_BUDGET_ROWS) { ShimmerStorageRow(shimmer) }
    ShimmerSectionHeader(shimmer, Modifier.padding(top = Dimens.Huge))
    repeat(times = APP_DATA_ROWS) { ShimmerStorageRow(shimmer) }
  }

/** Keep in sync with [SectionHeader] */
@Composable
private fun ShimmerSectionHeader(shimmer: Shimmer, modifier: Modifier = Modifier) =
  Row(modifier = modifier.sectionHeader().shimmer(shimmer), verticalAlignment = Bottom) {
    ShimmerLine(SectionTitleStyle, Modifier.width(ShimmerTitleWidth))
    Spacer(Modifier.weight(1f))
    ShimmerLine(SectionTotalStyle, Modifier.width(ShimmerSizeWidth))
  }

/** Keep in sync with [StorageRow] */
@Composable
private fun ShimmerStorageRow(shimmer: Shimmer) =
  Row(
    modifier = Modifier.storageRow(colors).shimmer(shimmer),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
  ) {
    ShimmerBlock(Modifier.size(TileSize), TileShape)
    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(2.dp)) {
      ShimmerLine(typography.bodyLarge, Modifier.fillMaxWidth(fraction = 0.4f))
      ShimmerLine(typography.labelMedium, Modifier.fillMaxWidth(fraction = 0.25f))
    }
    ShimmerLine(typography.labelMedium.tabular(), Modifier.width(ShimmerSizeWidth))
    Spacer(Modifier.size(TrailingIconSize))
    RowMenuButtonSpacer()
  }

private const val TILE_ALPHA = 0.15f
private const val SHIMMER_BUDGET_ROWS = 2
private const val APP_DATA_ROWS = 5
private val RowMinHeight = 64.dp
private val TileSize = 40.dp
private val TileShape = RowShape
private val TrailingIconSize = 24.dp
private val ShimmerTitleWidth = 96.dp
private val ShimmerSizeWidth = 56.dp
private const val KEY_LOGS = "logs"
private const val KEY_API_LOG = "apiLog"
private const val KEY_CACHE = "cache"
private const val KEY_PREFERENCES = "preferences"
private const val KEY_OTHER = "other"
