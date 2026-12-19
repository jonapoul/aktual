package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.BudgetState
import aktual.budget.budgeting.vm.CategoryRow
import aktual.budget.budgeting.vm.GroupRow
import aktual.budget.budgeting.vm.MonthBudget
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.core.icons.AktualIcons
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.l10n.Strings
import aktual.core.model.unaryPlus
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardShape
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.OnAction
import aktual.core.ui.StuckHeaders
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.card
import aktual.core.ui.formattedText
import aktual.core.ui.scrollbar
import aktual.core.ui.stringLong
import aktual.core.ui.stuckHeader
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.Bottom
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus

// How many month columns fit next to the category names.
// packages/desktop-client/src/components/budget/DynamicBudgetTable.tsx getNumPossibleMonths
internal fun fittingMonths(width: Dp): Int =
  ((width - ColumnsDS.chrome) / ColumnsDS.monthWidth).toInt().coerceIn(1, MAX_MONTHS)

// packages/desktop-client/src/components/budget/BudgetTable.tsx. The category names stay put while
// the months scroll sideways together
@Composable
internal fun BudgetColumns(
  state: BudgetState.Loaded,
  listState: LazyListState,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
  topPadding: Dp = 0.dp,
) {
  val columns = remember(state.months, state.month, state.monthCount) { state.columns() }
  val scroll = rememberScrollState()
  val cursor = remember { BudgetCursor() }
  val grid = remember(columns, state.type) { columns.grid(isTracking = state.type == Tracking) }
  val tableFocus = remember { FocusRequester() }

  // The column header and a group header stick below the top bar
  val density = LocalDensity.current
  val stuck = remember(listState, topPadding) { StuckHeaders(listState, topPadding) }
  val stickyHeight by
    rememberUpdatedState(with(density) { (BudgetDS.headerHeight * 2).roundToPx() })
  val topBarHeight by rememberUpdatedState(with(density) { topPadding.roundToPx() })
  val currentColumns by rememberUpdatedState(columns)

  // Watches the cursor in snapshotFlows, so moving it doesn't recompose the table
  LaunchedEffect(cursor, listState) {
    // Back to the table once an edit ends, so the arrow keys keep working
    launch {
      snapshotFlow { cursor.isEditing to cursor.selected }
        .collect { [isEditing, selected] ->
          if (!isEditing && selected != null) tableFocus.requestFocus()
        }
    }

    launch {
      snapshotFlow { cursor.selected?.category to currentColumns }
        .collectLatest { [category, columns] ->
          if (category == null) return@collectLatest
          val index = columns.itemKeys().indexOf(categoryKey(category))
          if (index >= 0) listState.reveal(index, stickyHeight, topBarHeight)
        }
    }
  }

  BoxWithConstraints(
    modifier =
      modifier
        .testTag(BudgetTags.Columns)
        .focusRequester(tableFocus)
        .onKeyEvent { event -> event.moveCursor(cursor, grid) }
        .focusable(),
  ) {
    val layout =
      ColumnsLayout(
        monthWidth = maxOf(ColumnsDS.monthWidth, (maxWidth - ColumnsDS.chrome) / columns.size),
        scroll = scroll,
      )

    LazyColumn(
      modifier = Modifier.scrollbar(listState, PaddingValues(top = topPadding)),
      state = listState,
      contentPadding = BudgetDS.listPadding(top = topPadding),
    ) {
      budgetColumns(state, columns, layout, cursor, grid, stuck, onAction)
      item(key = "bottom") {
        // Room to scroll the last row out from under the add button
        VerticalSpacer(FabClearance)
        BottomSpacing()
      }
    }
  }
}

private fun LazyListScope.budgetColumns(
  state: BudgetState.Loaded,
  columns: ImmutableList<MonthColumn>,
  layout: ColumnsLayout,
  cursor: BudgetCursor,
  grid: BudgetGrid,
  stuck: StuckHeaders,
  onAction: OnAction<BudgetAction>,
) {
  val quickActions = QuickAction.available(state.type, state.templatesEnabled)

  item(key = "summaries") {
    Summaries(state = state, columns = columns, layout = layout, onAction = onAction)
  }

  stuckHeader(key = "header", stuck = stuck) { modifier ->
    ColumnHeaders(modifier = modifier, columns = columns, layout = layout)
  }

  // Every month has the same groups and categories
  val template = columns.firstNotNullOfOrNull { it.budget } ?: return

  for (group in template.groups) {
    stuckHeader(key = "group-${group.id.value}", stuck = stuck) { modifier ->
      GroupHeaderRow(
        modifier = modifier,
        group = group,
        isIncome = false,
        onAction = onAction,
        nameWidth = ColumnsDS.categoryWidth,
      ) {
        Months(columns, layout) { column ->
          val month = column.groups[group.id] ?: return@Months
          GroupBudgetedCell(
            month = column.month,
            group = month,
            actions = quickActions,
            onAction = onAction,
          )
          AmountCell(amount = month.spent, bold = true)
          AmountCell(
            amount = month.balance,
            color = balanceColors(month.balance).content,
            bold = true,
          )
        }
      }
    }

    if (!group.isCollapsed) {
      items(
        items = group.categories,
        key = { categoryKey(it.id) },
        contentType = { "category" },
      ) { category ->
        CategoryRowLayout(
          modifier = Modifier.animateItem(),
          category = category,
          nameWidth = ColumnsDS.categoryWidth,
          onOpen = { onAction(OpenCategory(state.openMonth, category.id)) },
        ) {
          Months(columns, layout) { column ->
            val month = column.categories[category.id] ?: return@Months
            BudgetedCell(
              cell = BudgetCell(column.month, category.id),
              amount = month.budgeted,
              name = category.name,
              actions = quickActions,
              cursor = cursor,
              grid = grid,
              onAction = onAction,
            )
            AmountCell(
              amount = month.spent,
              color = if (month.spent == Zero) colors.textTertiary else colors.tableText,
            )
            BalanceCell(
              month = column.month,
              category = month,
              type = state.type,
              toBudget = column.budget?.toBudget,
              onAction = onAction,
            )
          }
        }
      }
    }
  }

  val income = template.income ?: return
  incomeColumns(state, income, columns, layout, cursor, grid, stuck, onAction)
}

private fun LazyListScope.incomeColumns(
  state: BudgetState.Loaded,
  income: GroupRow,
  columns: ImmutableList<MonthColumn>,
  layout: ColumnsLayout,
  cursor: BudgetCursor,
  grid: BudgetGrid,
  stuck: StuckHeaders,
  onAction: OnAction<BudgetAction>,
) {
  val isTracking = state.type == Tracking
  val quickActions = QuickAction.available(state.type, state.templatesEnabled)

  stuckHeader(key = "group-${income.id.value}", stuck = stuck) { modifier ->
    GroupHeaderRow(
      modifier = modifier,
      group = income,
      isIncome = true,
      onAction = onAction,
      nameWidth = ColumnsDS.categoryWidth,
    ) {
      Months(columns, layout) { column ->
        val month = column.groups[income.id] ?: return@Months
        if (isTracking) {
          GroupBudgetedCell(
            month = column.month,
            group = month,
            actions = quickActions,
            onAction = onAction,
          )
        } else {
          Spacer(modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.weight(1f))
        AmountCell(
          amount = month.spent,
          color = if (month.spent > Zero) colors.numberPositive else colors.tableText,
          bold = true,
          includeSign = true,
        )
      }
    }
  }

  if (!income.isCollapsed) {
    items(
      items = income.categories,
      key = { categoryKey(it.id) },
      contentType = { "income-category" },
    ) { category ->
      CategoryRowLayout(
        modifier = Modifier.animateItem(),
        category = category,
        nameWidth = ColumnsDS.categoryWidth,
        onOpen = { onAction(OpenCategory(state.openMonth, category.id)) },
      ) {
        Months(columns, layout) { column ->
          val month = column.categories[category.id] ?: return@Months
          // Envelope budgets don't budget income, as upstream shows Received only
          if (isTracking) {
            BudgetedCell(
              cell = BudgetCell(column.month, category.id),
              amount = month.budgeted,
              name = category.name,
              actions = quickActions,
              cursor = cursor,
              grid = grid,
              onAction = onAction,
            )
          } else {
            Spacer(modifier = Modifier.weight(1f))
          }
          Spacer(modifier = Modifier.weight(1f))
          ReceivedAmount(category = month, modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

// packages/desktop-client/src/components/budget/BudgetSummaries.tsx
@Composable
private fun Summaries(
  state: BudgetState.Loaded,
  columns: ImmutableList<MonthColumn>,
  layout: ColumnsLayout,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
) {
  val uncategorised = columns.firstNotNullOfOrNull { column ->
    column.budget?.banners?.firstOrNull { it is Uncategorised }
  }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = BudgetDS.rowPadding)
        .padding(bottom = Dimens.Large),
    verticalAlignment = Bottom,
  ) {
    Box(modifier = Modifier.width(ColumnsDS.categoryWidth).padding(end = ColumnsDS.monthGap)) {
      if (uncategorised != null) {
        BannerRow(
          banner = uncategorised,
          month = state.month,
          type = state.type,
          onAction = onAction,
        )
      }
    }

    Row(modifier = Modifier.weight(1f).horizontalScroll(layout.scroll)) {
      columns.fastForEach { column ->
        SummaryCard(
          modifier = Modifier.width(layout.monthWidth).padding(start = ColumnsDS.monthGap),
          onClick = { onAction(OpenSheet(SheetRequest.SummarySheet(column.month))) },
          onAction = onAction,
          column = column,
          isCurrent = column.month == state.current,
          templates = state.templatesEnabled,
        )
      }
    }
  }
}

@Composable
private fun SummaryCard(
  column: MonthColumn,
  isCurrent: Boolean,
  templates: Boolean,
  onClick: () -> Unit,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
) {
  val label = Strings.budgetingSummaryOpen(column.month.stringLong())
  Column(
    modifier =
      modifier
        .card(colors)
        .then(if (isCurrent) Modifier.border(2.dp, colors.accentBorder, CardShape) else Modifier)
        .clickable(onClickLabel = label, role = Button, onClick = onClick)
        .padding(Dimens.VeryLarge),
    verticalArrangement = Arrangement.spacedBy(Dimens.Large),
  ) {
    SummaryLine {
      Text(
        text = column.month.stringLong(),
        fontSize = textSizes.mediumPlus,
        fontWeight = SemiBold,
        maxLines = 1,
      )
      if (isCurrent) {
        Text(
          modifier = Modifier.weight(1f).padding(horizontal = Dimens.Medium),
          text = Strings.commonThisMonth,
          fontSize = textSizes.smallPlus,
          fontWeight = Medium,
          color = colors.accentText,
          maxLines = 1,
          textAlign = End,
        )
      }
      MonthMenu(month = column.month, templates = templates, onAction = onAction)
    }

    val summary = column.budget?.summary ?: return@Column

    summary.breakdown().fastForEach { [label, amount] ->
      SummaryLine {
        Text(
          text = label,
          fontSize = textSizes.smallPlus,
          color = colors.textTertiary,
          maxLines = 1,
        )
        SummaryAmount(
          amount = amount,
          includeSign = false,
          fontSize = textSizes.smallPlus,
          color = colors.text,
        )
      }
    }

    HorizontalDivider()

    val headline = summary.headline()
    SummaryLine {
      Text(
        text = headline.label,
        fontSize = textSizes.smallPlus,
        color = colors.textTertiary,
        maxLines = 1,
      )
      SummaryAmount(
        amount = headline.amount,
        includeSign = true,
        fontSize = textSizes.largePlus,
        color = headline.color,
      )
    }
  }
}

@Composable
private fun MonthMenu(month: YearMonth, templates: Boolean, onAction: OnAction<BudgetAction>) {
  var expanded by remember { mutableStateOf(false) }
  val actions = monthActions(month, templates, onAction)
  Box {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.budgetingMonthMenu(month.stringLong()),
      onClick = { expanded = true },
    )
    AktualDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      actions.fastForEach { action ->
        AktualDropdownMenuItem(
          text = action.label,
          onClick = {
            expanded = false
            action.onClick()
          },
        )
      }
    }
  }
}

@Composable
private fun SummaryLine(content: @Composable RowScope.() -> Unit) =
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = CenterVertically,
    content = content,
  )

@Composable
private fun SummaryAmount(
  amount: Amount,
  includeSign: Boolean,
  fontSize: TextUnit,
  color: Color,
) =
  Text(
    text = amount.formattedText(includeSign = includeSign),
    fontSize = fontSize,
    fontWeight = if (includeSign) SemiBold else Normal,
    style = TabularFigures,
    color = color,
    maxLines = 1,
  )

@Composable
private fun ColumnHeaders(
  columns: ImmutableList<MonthColumn>,
  layout: ColumnsLayout,
  modifier: Modifier = Modifier,
) {
  TableRow(
    modifier = modifier.background(colors.tableHeaderBackground, TopShape),
    height = BudgetDS.headerHeight,
  ) {
    HeaderLabel(
      text = Strings.commonCategory,
      modifier = Modifier.width(ColumnsDS.categoryWidth),
    )
    Months(columns, layout) {
      HeaderCell(text = Strings.commonBudgeted)
      HeaderCell(text = Strings.commonSpent)
      HeaderCell(text = Strings.commonBalance)
    }
  }
}

// One set of cells per month. Nothing is shown for a month that hasn't loaded
@Composable
private fun RowScope.Months(
  columns: ImmutableList<MonthColumn>,
  layout: ColumnsLayout,
  cells: @Composable RowScope.(MonthColumn) -> Unit,
) {
  Row(modifier = Modifier.weight(1f).horizontalScroll(layout.scroll)) {
    columns.fastForEach { column ->
      Row(
        modifier = Modifier.width(layout.monthWidth).padding(start = ColumnsDS.monthGap),
        verticalAlignment = CenterVertically,
      ) {
        cells(column)
      }
    }
  }
}

@Composable
private fun RowScope.HeaderCell(text: String) =
  HeaderLabel(text = text, modifier = Modifier.weight(1f), textAlign = End)

@Composable
private fun RowScope.AmountCell(
  amount: Amount,
  color: Color = colors.tableText,
  bold: Boolean = false,
  includeSign: Boolean = false,
) =
  AmountText(
    amount = amount,
    modifier = Modifier.weight(1f),
    color = color,
    bold = bold,
    includeSign = includeSign,
  )

// Upstream opens a visible group's budget menu from its budgeted cell on desktop
// (actualbudget/actual#9492)
@Composable
private fun RowScope.GroupBudgetedCell(
  month: YearMonth,
  group: GroupRow,
  actions: ImmutableList<QuickAction>,
  onAction: OnAction<BudgetAction>,
) {
  if (group.isHidden) {
    AmountCell(amount = group.budgeted, bold = true)
    return
  }
  var expanded by remember { mutableStateOf(false) }
  Box(
    modifier =
      Modifier.weight(1f)
        .clickable(
          onClickLabel = Strings.budgetingGroupBudgetOptions(group.name),
          role = Button,
          onClick = { expanded = true },
        ),
    contentAlignment = CenterEnd,
  ) {
    AmountText(amount = group.budgeted, bold = true)
    // Only composed while open, as every cell has one
    if (expanded) {
      AktualDropdownMenu(expanded = true, onDismissRequest = { expanded = false }) {
        groupBudgetActions(month, group.id, actions, onAction).fastForEach { action ->
          AktualDropdownMenuItem(
            text = action.label,
            onClick = {
              expanded = false
              action.onClick()
            },
          )
        }
      }
    }
  }
}

// Income is budgeted for in tracking budgets only, and what's received sits under Balance
// Upstream opens the balance menu from the balance cell on desktop
@Composable
private fun RowScope.BalanceCell(
  month: YearMonth,
  category: CategoryRow,
  type: BudgetType,
  toBudget: Amount?,
  onAction: OnAction<BudgetAction>,
) {
  val goal = category.goalStatus()
  var expanded by remember { mutableStateOf(false) }
  Box(
    modifier =
      Modifier.weight(1f)
        .clickable(
          onClickLabel = Strings.budgetingBalanceOptions(category.name),
          role = Button,
          onClick = { expanded = true },
        ),
    contentAlignment = CenterEnd,
  ) {
    BalancePill(balance = category.balance, carryover = category.carryover, goal = goal)
    // Only composed while open, as every cell has one
    if (expanded) {
      AktualDropdownMenu(expanded = true, onDismissRequest = { expanded = false }) {
        if (goal != null) {
          GoalSection(
            modifier = Modifier.padding(horizontal = Dimens.Large, vertical = Dimens.Medium),
            status = goal,
          )
          HorizontalDivider()
        }
        balanceActions(month, category, type, toBudget, onAction).fastForEach { action ->
          AktualDropdownMenuItem(
            text = action.label,
            onClick = {
              expanded = false
              action.onClick()
            },
          )
        }
      }
    }
  }
}

@Immutable
private value class MonthColumn(
  val month: YearMonth,
  val budget: MonthBudget?,
  val groups: Map<CategoryGroupId, GroupRow>,
  val categories: Map<CategoryId, CategoryRow>,
)

@Immutable private value class ColumnsLayout(val monthWidth: Dp, val scroll: ScrollState)

// The current month when it's showing, otherwise the first one shown
private val BudgetState.Loaded.openMonth: YearMonth
  get() = if (current in month..lastMonth) current else month

private fun categoryKey(id: CategoryId) = "category-${id.value}"

// The item keys budgetColumns lays out, to find a row's index while it's off screen
private fun List<MonthColumn>.itemKeys(): List<String> = buildList {
  +"summaries"
  +"header"
  val template = this@itemKeys.firstNotNullOfOrNull { it.budget } ?: return@buildList
  for (group in template.groups + listOfNotNull(template.income)) {
    +"group-${group.id.value}"
    if (!group.isCollapsed) group.categories.forEach { +categoryKey(it.id) }
  }
}

// Rows that can be edited: expense categories, and income ones in tracking budgets
private fun List<MonthColumn>.grid(isTracking: Boolean): BudgetGrid {
  val template = firstNotNullOfOrNull { it.budget }
  val groups = template?.groups.orEmpty() + listOfNotNull(template?.income?.takeIf { isTracking })
  return BudgetGrid(
    months = map { it.month }.toImmutableList(),
    rows =
      groups
        .asSequence()
        .filter { !it.isCollapsed }
        .flatMap { it.categories }
        .map { it.id }
        .toImmutableList(),
  )
}

// Scrolls just enough to show the row below the sticky headers, jumping first if it's off screen
private suspend fun LazyListState.reveal(index: Int, stickyHeight: Int, topBarHeight: Int) {
  if (layoutInfo.visibleItemsInfo.none { it.index == index }) {
    scrollToItem(index)
    scrollBy(-stickyHeight.toFloat())
  }
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return
  val top = info.viewportStartOffset + topBarHeight + stickyHeight
  val bottom = info.viewportEndOffset - info.afterContentPadding
  when {
    item.offset < top -> animateScrollBy((item.offset - top).toFloat())
    item.offset + item.size > bottom ->
      animateScrollBy((item.offset + item.size - bottom).toFloat())
  }
}

private fun BudgetState.Loaded.columns(): ImmutableList<MonthColumn> =
  List(monthCount) { index ->
      val shown = month.plus(index, MONTH)
      val budget = this[shown]
      val groups = budget?.run { groups + listOfNotNull(income) }.orEmpty()
      MonthColumn(
        month = shown,
        budget = budget,
        groups = groups.associateBy { it.id },
        categories = groups.flatMap { it.categories }.associateBy { it.id },
      )
    }
    .toImmutableList()

private object ColumnsDS {
  val categoryWidth = 220.dp
  val monthWidth = 280.dp
  val monthGap = Dimens.Large

  // Everything beside the months: list and row padding, and the category names
  val chrome = categoryWidth + (BudgetDS.rowPadding + Dimens.ScreenPadding) * 2
}

private const val MAX_MONTHS = 4
