package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.Banner
import aktual.budget.budgeting.vm.BudgetSummary
import aktual.budget.budgeting.vm.CategoryRow
import aktual.budget.budgeting.vm.GroupRow
import aktual.budget.budgeting.vm.MonthBudget
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.GoalStatus
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.CheveronDown
import aktual.core.icons.CheveronRight
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.fontFamily
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BasicTextButton
import aktual.core.ui.CardRow
import aktual.core.ui.CardShape
import aktual.core.ui.Chip
import aktual.core.ui.ChipColors
import aktual.core.ui.Dimens
import aktual.core.ui.ExpandChevron
import aktual.core.ui.OnAction
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerChip
import aktual.core.ui.ShimmerLine
import aktual.core.ui.StuckHeaders
import aktual.core.ui.card
import aktual.core.ui.formattedString
import aktual.core.ui.formattedText
import aktual.core.ui.redacted
import aktual.core.ui.stringLong
import aktual.core.ui.stuckHeader
import aktual.core.ui.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.YearMonth

// packages/desktop-client/src/components/mobile/budget/BudgetTable.tsx
// Keep in sync with [ShimmerBudgetTable]
internal fun LazyListScope.budgetTable(
  budget: MonthBudget,
  type: BudgetType,
  showSpent: Boolean,
  stuck: StuckHeaders,
  onAction: OnAction<BudgetAction>,
) {
  item(key = "summary") {
    SummaryCard(
      summary = budget.summary,
      label = Strings.budgetingSummaryOpen(budget.month.stringLong()),
      onClick = { onAction(OpenSheet(SheetRequest.SummarySheet(budget.month))) },
      modifier = Modifier.padding(bottom = Dimens.Large),
    )
  }

  items(
    items = budget.banners,
    key = { it::class.simpleName.orEmpty() },
    contentType = { "banner" },
  ) { banner ->
    BannerRow(
      banner = banner,
      month = budget.month,
      type = type,
      onAction = onAction,
      modifier = Modifier.padding(bottom = Dimens.Large),
    )
  }

  item(key = "header") { ColumnHeader(showSpent = showSpent, onAction = onAction) }

  for (group in budget.groups) {
    stuckHeader(key = "group-${group.id.value}", stuck = stuck) { modifier ->
      GroupHeader(
        modifier = modifier,
        group = group,
        showSpent = showSpent,
        onAction = onAction,
        onOpenMenu = { onAction(OpenSheet(SheetRequest.GroupSheet(budget.month, group.id))) },
        onOpenBudgetMenu = {
          onAction(OpenSheet(SheetRequest.GroupSheet(budget.month, group.id, Budget)))
        },
      )
    }

    if (!group.isCollapsed) {
      items(
        items = group.categories,
        key = { "category-${it.id.value}" },
        contentType = { "category" },
      ) { category ->
        CategoryItem(
          modifier = Modifier.animateItem(),
          category = category,
          showSpent = showSpent,
          onBalance = { onAction(OpenSheet(SheetRequest.BalanceSheet(budget.month, category.id))) },
          onEdit = { onAction(OpenSheet(SheetRequest.EditSheet(budget.month, category.id))) },
          onOpen = { onAction(OpenCategory(budget.month, category.id)) },
        )
      }
    }
  }

  val income = budget.income ?: return
  val isTracking = type == Tracking

  item(key = "income-header") {
    IncomeColumnHeader(isTracking = isTracking, modifier = Modifier.animateItem())
  }

  stuckHeader(key = "group-${income.id.value}", stuck = stuck) { modifier ->
    IncomeGroupHeader(
      modifier = modifier,
      group = income,
      isTracking = isTracking,
      onAction = onAction,
      onOpenMenu = { onAction(OpenSheet(SheetRequest.GroupSheet(budget.month, income.id))) },
      onOpenBudgetMenu = {
        onAction(OpenSheet(SheetRequest.GroupSheet(budget.month, income.id, Budget)))
      },
    )
  }

  if (!income.isCollapsed) {
    items(
      items = income.categories,
      key = { "category-${it.id.value}" },
      contentType = { "income-category" },
    ) { category ->
      IncomeItem(
        modifier = Modifier.animateItem(),
        category = category,
        isTracking = isTracking,
        onEdit = { onAction(OpenSheet(SheetRequest.EditSheet(budget.month, category.id))) },
        onOpen = { onAction(OpenCategory(budget.month, category.id)) },
      )
    }
  }
}

@Composable
private fun SummaryCard(
  summary: BudgetSummary,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CardRow(
    modifier = modifier.fillMaxWidth(),
    onClick = onClick,
    onClickLabel = label,
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = CenterVertically,
  ) {
    Headline(headline = summary.headline())
    Breakdown(lines = summary.breakdown())
  }
}

internal value class SummaryHeadline(val label: String, val amount: Amount, val color: Color)

@Composable
internal fun BudgetSummary.headline(): SummaryHeadline =
  when (this) {
    is Envelope ->
      SummaryHeadline(
        label = if (toBudget < Zero) Strings.commonOverbudgeted else Strings.commonToBudget,
        amount = toBudget,
        color =
          when {
            toBudget < Zero -> colors.toBudgetNegative
            toBudget > Zero -> colors.toBudgetPositive
            else -> colors.toBudgetZero
          },
      )

    is Tracking ->
      SummaryHeadline(
        label =
          when {
            isProjected -> Strings.budgetingProjectedSavings
            saved < Zero -> Strings.commonOverspent
            else -> Strings.budgetingSaved
          },
        amount = saved,
        color =
          when {
            isProjected -> colors.warningText
            saved < Zero -> colors.errorTextDark
            else -> colors.text
          },
      )
  }

@Composable
internal fun BudgetSummary.breakdown(): ImmutableList<Pair<String, Amount>> =
  when (this) {
    is Envelope ->
      persistentListOf(
        Strings.budgetingAvailable to available,
        Strings.commonBudgeted to budgeted,
      )

    is Tracking ->
      persistentListOf(Strings.commonBudgeted to budgeted, Strings.commonSpent to spent)
  }

@Composable
private fun Headline(headline: SummaryHeadline, modifier: Modifier = Modifier) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
    Text(
      text = headline.label,
      fontSize = textSizes.smallPlus,
      color = colors.textTertiary,
    )
    Text(
      text = headline.amount.formattedText(includeSign = true),
      style = typography.headlineSmall.tabular(),
      fontWeight = SemiBold,
      color = headline.color,
      maxLines = 1,
    )
  }
}

@Composable
private fun Breakdown(lines: ImmutableList<Pair<String, Amount>>, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    lines.fastForEach { [label, amount] ->
      Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
        verticalAlignment = CenterVertically,
      ) {
        Text(
          text = label,
          fontSize = textSizes.smallPlus,
          color = colors.textTertiary,
        )
        Text(
          text = amount.formattedText(),
          fontSize = textSizes.smallPlus,
          style = TabularFigures,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
internal fun BannerRow(
  banner: Banner,
  month: YearMonth,
  type: BudgetType,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
) {
  val isWarning = banner is Uncategorised
  val background = if (isWarning) colors.warningBackground else colors.errorBackground
  val border = if (isWarning) colors.warning else colors.error
  val text = if (isWarning) colors.warningText else colors.errorText

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 40.dp)
        .background(background, CardShape)
        .border(1.dp, border, CardShape)
        .padding(start = Dimens.VeryLarge, end = Dimens.Medium),
    horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(18.dp),
      imageVector = AktualIcons.AlertTriangle,
      contentDescription = null,
      tint = text,
    )

    Text(
      modifier = Modifier.weight(1f).padding(vertical = Dimens.Large),
      text =
        when (banner) {
          is Uncategorised -> Plurals.homeAttentionUncategorised(banner.count, banner.count)
          is Overspent ->
            Plurals.budgetingBannerOverspent(
              banner.count,
              banner.count,
              banner.total.formattedString(),
            )
          is Overbudgeted -> Strings.budgetingBannerOverbudgeted
        }.redacted(),
      fontSize = textSizes.medium,
      color = text,
      maxLines = 2,
      overflow = Ellipsis,
    )

    // packages/desktop-client/src/components/mobile/budget/BudgetPage.tsx OverbudgetedBanner and
    // OverspendingBanner. Tracking budgets can't cover overspending
    val action =
      when (banner) {
        is Uncategorised -> Strings.commonReview to ReviewUncategorised
        is Overspent if type == Envelope ->
          Strings.budgetingBannerCover to OpenSheet(SheetRequest.OverspentSheet(month))
        is Overspent -> null
        is Overbudgeted ->
          Strings.budgetingBannerCover to OpenSheet(SheetRequest.CoverOverbudgetedSheet(month))
      }
    // Keeps a one-line banner 40dp tall, as the button would otherwise pad itself to 48dp
    if (action != null) {
      CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Unspecified) {
        BasicTextButton(
          text = action.first,
          style = LocalTextStyle.current.copy(fontWeight = SemiBold),
          colors = { ButtonDefaults.textButtonColors(contentColor = text) },
          onClick = { onAction(action.second) },
        )
      }
    }
  }
}

@Composable
private fun ColumnHeader(
  showSpent: Boolean,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
) {
  TableRow(
    modifier = modifier.background(colors.tableHeaderBackground, TopShape),
    height = BudgetDS.headerHeight,
  ) {
    HeaderLabel(text = Strings.commonCategory, modifier = Modifier.weight(1f))

    Row(
      modifier =
        Modifier.width(BudgetDS.valueWidth).clickable(
          onClickLabel =
            if (showSpent) Strings.budgetingToggleBudgeted else Strings.budgetingToggleSpent,
          role = Button,
        ) {
          onAction(ToggleSpent)
        },
      horizontalArrangement = Arrangement.End,
      verticalAlignment = CenterVertically,
    ) {
      Text(
        text = if (showSpent) Strings.commonSpent else Strings.commonBudgeted,
        fontSize = textSizes.smallPlus,
        fontWeight = Medium,
        color = colors.accentText,
      )
      Icon(
        modifier = Modifier.size(16.dp),
        imageVector = AktualIcons.CheveronDown,
        contentDescription = null,
        tint = colors.accentText,
      )
    }

    HeaderLabel(
      text = Strings.commonBalance,
      modifier = Modifier.width(BudgetDS.balanceWidth),
      textAlign = End,
    )
  }
}

@Composable
private fun IncomeColumnHeader(isTracking: Boolean, modifier: Modifier = Modifier) {
  TableRow(
    modifier =
      modifier.padding(top = Dimens.Huge).background(colors.tableHeaderBackground, TopShape),
    height = BudgetDS.headerHeight,
  ) {
    Spacer(modifier = Modifier.weight(1f))
    if (isTracking) {
      HeaderLabel(
        text = Strings.commonBudgeted,
        modifier = Modifier.width(BudgetDS.valueWidth),
        textAlign = End,
      )
    }
    HeaderLabel(
      text = Strings.budgetingColumnReceived,
      modifier = Modifier.width(BudgetDS.balanceWidth),
      textAlign = End,
    )
  }
}

@Composable
internal fun HeaderLabel(
  text: String,
  modifier: Modifier = Modifier,
  textAlign: TextAlign = Start,
) =
  Text(
    modifier = modifier,
    text = text,
    fontSize = textSizes.smallPlus,
    color = colors.tableHeaderText,
    textAlign = textAlign,
    maxLines = 1,
  )

@Composable
private fun GroupHeader(
  group: GroupRow,
  showSpent: Boolean,
  onAction: OnAction<BudgetAction>,
  onOpenMenu: () -> Unit,
  onOpenBudgetMenu: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GroupHeaderRow(
    group = group,
    isIncome = false,
    onAction = onAction,
    modifier = modifier,
    onOpenMenu = onOpenMenu,
  ) {
    if (showSpent) {
      AmountText(amount = group.spent, modifier = Modifier.width(BudgetDS.valueWidth), bold = true)
    } else {
      GroupBudgetedAmount(group = group, onOpenBudgetMenu = onOpenBudgetMenu)
    }
    AmountText(
      amount = group.balance,
      modifier = Modifier.width(BudgetDS.balanceWidth),
      color = balanceColors(group.balance).content,
      bold = true,
    )
  }
}

@Composable
private fun IncomeGroupHeader(
  group: GroupRow,
  isTracking: Boolean,
  onAction: OnAction<BudgetAction>,
  onOpenMenu: () -> Unit,
  onOpenBudgetMenu: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GroupHeaderRow(
    group = group,
    isIncome = true,
    onAction = onAction,
    modifier = modifier,
    onOpenMenu = onOpenMenu,
  ) {
    if (isTracking) {
      GroupBudgetedAmount(group = group, onOpenBudgetMenu = onOpenBudgetMenu)
    }
    AmountText(amount = group.spent, modifier = Modifier.width(BudgetDS.balanceWidth), bold = true)
  }
}

// packages/desktop-client/src/components/mobile/budget/GroupBudgetCell.tsx: tapping a visible
// group's budgeted amount opens its budget menu
@Composable
private fun GroupBudgetedAmount(group: GroupRow, onOpenBudgetMenu: () -> Unit) {
  val modifier = Modifier.width(BudgetDS.valueWidth).height(BudgetDS.headerHeight)
  Box(
    modifier =
      if (group.isHidden) {
        modifier
      } else {
        modifier.clickable(
          onClickLabel = Strings.budgetingGroupBudgetOptions(group.name),
          role = Button,
          onClick = onOpenBudgetMenu,
        )
      },
    contentAlignment = CenterEnd,
  ) {
    AmountText(amount = group.budgeted, bold = true)
  }
}

// Without a name width, the name takes the space the amounts leave. A long press or right click
// opens the group's menu, as a popup unless [onOpenMenu] shows it somewhere else
@Composable
internal fun GroupHeaderRow(
  group: GroupRow,
  isIncome: Boolean,
  onAction: OnAction<BudgetAction>,
  modifier: Modifier = Modifier,
  nameWidth: Dp? = null,
  onOpenMenu: (() -> Unit)? = null,
  amounts: @Composable RowScope.() -> Unit,
) {
  var isMenuOpen by remember { mutableStateOf(false) }
  val openMenu = onOpenMenu ?: { isMenuOpen = true }
  val label =
    if (group.isCollapsed) {
      Strings.commonExpand(group.name)
    } else {
      Strings.commonCollapse(group.name)
    }

  Column(modifier = modifier.fillMaxWidth().background(colors.tableRowHeaderBackground)) {
    HorizontalDivider()
    Box {
      GroupHeaderContent(
        group = group,
        label = label,
        nameWidth = nameWidth,
        onAction = onAction,
        onOpenMenu = openMenu,
        amounts = amounts,
      )

      if (onOpenMenu == null) {
        AktualDropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
          groupActions(group, isIncome, onAction).fastForEach { action ->
            AktualDropdownMenuItem(
              text = action.label,
              leadingIcon = action.icon,
              color = if (action.isDestructive) colors.errorText else colors.menuItemText,
              onClick = {
                isMenuOpen = false
                action.onClick()
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun GroupHeaderContent(
  group: GroupRow,
  label: String,
  nameWidth: Dp?,
  onAction: OnAction<BudgetAction>,
  onOpenMenu: () -> Unit,
  amounts: @Composable RowScope.() -> Unit,
) {
  TableRow(
    modifier =
      Modifier.alpha(if (group.isHidden) HIDDEN_ALPHA else 1f)
        .onSecondaryPress(onOpenMenu)
        .combinedClickable(
          onClickLabel = label,
          role = Button,
          onLongClickLabel = Strings.commonOptionsFor(group.name),
          onLongClick = onOpenMenu,
        ) {
          onAction(ToggleGroup(group.id))
        },
    height = BudgetDS.headerHeight,
  ) {
    Row(
      modifier = if (nameWidth == null) Modifier.weight(1f) else Modifier.width(nameWidth),
      horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
      verticalAlignment = CenterVertically,
    ) {
      ExpandChevron(
        modifier = Modifier.size(16.dp),
        isExpanded = !group.isCollapsed,
        contentDescription = null,
        tint = colors.tableRowHeaderText,
      )
      Text(
        text = group.name,
        fontSize = textSizes.medium,
        fontWeight = SemiBold,
        color = colors.tableRowHeaderText,
        maxLines = 1,
        overflow = Ellipsis,
      )
    }
    amounts()
  }
}

private fun Modifier.onSecondaryPress(onPress: () -> Unit): Modifier =
  pointerInput(onPress) {
    awaitPointerEventScope {
      while (true) {
        val event = awaitPointerEvent()
        if (event.type == Press && event.buttons.isSecondaryPressed) {
          event.changes.forEach { it.consume() }
          onPress()
        }
      }
    }
  }

// Only the budgeted amount can be edited, so Spent isn't tappable
@Composable
private fun CategoryItem(
  category: CategoryRow,
  showSpent: Boolean,
  onEdit: () -> Unit,
  onBalance: () -> Unit,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CategoryRowLayout(category = category, onOpen = onOpen, modifier = modifier) {
    if (showSpent) {
      AmountText(amount = category.spent, modifier = Modifier.width(BudgetDS.valueWidth))
    } else {
      EditableAmount(amount = category.budgeted, name = category.name, onEdit = onEdit)
    }
    val balanceLabel = Strings.budgetingBalanceOptions(category.name)
    Box(
      modifier =
        Modifier.width(BudgetDS.balanceWidth)
          .height(BudgetDS.rowHeight)
          .clickable(onClickLabel = balanceLabel, role = Button, onClick = onBalance),
      contentAlignment = CenterEnd,
    ) {
      BalancePill(
        balance = category.balance,
        carryover = category.carryover,
        goal = category.goalStatus(),
      )
    }
  }
}

// Envelope budgets don't budget income, as upstream shows Received only
@Composable
private fun IncomeItem(
  category: CategoryRow,
  isTracking: Boolean,
  onEdit: () -> Unit,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CategoryRowLayout(category = category, onOpen = onOpen, modifier = modifier) {
    if (isTracking) {
      EditableAmount(amount = category.budgeted, name = category.name, onEdit = onEdit)
    }
    ReceivedAmount(category = category, modifier = Modifier.width(BudgetDS.balanceWidth))
  }
}

// Income counts what was received towards a long-term goal, as it has no balance of its own
@Composable
internal fun ReceivedAmount(category: CategoryRow, modifier: Modifier = Modifier) {
  val received = category.spent
  val goal = category.goal?.status(category.budgeted, balance = received)
  val ringPercent = goal?.ringPercent(received)
  val state = goal?.stateLabel(ringPercent)
  val defaultColor = if (received > Zero) colors.numberPositive else colors.tableText
  Row(
    modifier =
      modifier.semantics(mergeDescendants = true) {
        if (state != null) stateDescription = state
      },
    horizontalArrangement = Arrangement.spacedBy(Dimens.Small, Alignment.End),
    verticalAlignment = CenterVertically,
  ) {
    if (goal != null && ringPercent != null) {
      GoalProgressRing(percent = ringPercent, color = goal.color())
    }
    AmountText(amount = received, color = goal?.color() ?: defaultColor, includeSign = true)
  }
}

@Composable
private fun EditableAmount(amount: Amount, name: String, onEdit: () -> Unit) {
  val label = Strings.budgetingEditBudget(name)
  Box(
    modifier =
      Modifier.width(BudgetDS.valueWidth)
        .height(BudgetDS.rowHeight)
        .clickable(onClickLabel = label, role = Button, onClick = onEdit),
    contentAlignment = CenterEnd,
  ) {
    AmountText(amount = amount)
  }
}

@Composable
internal fun CategoryRowLayout(
  category: CategoryRow,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
  nameWidth: Dp? = null,
  amounts: @Composable RowScope.() -> Unit,
) {
  val openLabel = Strings.commonOpen(category.name)
  Column(modifier = modifier.fillMaxWidth().background(colors.background)) {
    HorizontalDivider()
    TableRow(
      modifier =
        Modifier.alpha(if (category.isHidden) HIDDEN_ALPHA else 1f).padding(start = CategoryInset),
      height = BudgetDS.rowHeight,
    ) {
      val baseModifier =
        if (nameWidth == null) Modifier.weight(1f) else Modifier.width(nameWidth - CategoryInset)
      Box(
        modifier =
          baseModifier
            .height(BudgetDS.rowHeight)
            .clickable(onClickLabel = openLabel, role = Button, onClick = onOpen),
        contentAlignment = CenterStart,
      ) {
        Text(
          text = category.name,
          fontSize = textSizes.medium,
          color = colors.tableText,
          maxLines = 1,
          overflow = Ellipsis,
        )
      }

      amounts()
    }
  }
}

@Composable
internal fun TableRow(
  height: Dp,
  modifier: Modifier = Modifier,
  content: @Composable RowScope.() -> Unit,
) =
  Row(
    modifier = modifier.fillMaxWidth().height(height).padding(horizontal = BudgetDS.rowPadding),
    verticalAlignment = CenterVertically,
    content = content,
  )

@Composable
internal fun AmountText(
  amount: Amount,
  modifier: Modifier = Modifier,
  color: Color = colors.tableText,
  bold: Boolean = false,
  includeSign: Boolean = false,
) =
  Text(
    modifier = modifier,
    text = amount.formattedText(includeSign = includeSign),
    fontSize = textSizes.medium,
    fontWeight = if (bold) SemiBold else Normal,
    style = TabularFigures,
    color = color,
    textAlign = End,
    maxLines = 1,
  )

// packages/desktop-client/src/components/budget/BalanceWithCarryover.tsx
@Composable
internal fun BalancePill(
  balance: Amount,
  carryover: Boolean,
  modifier: Modifier = Modifier,
  goal: GoalStatus? = null,
) {
  val pill = balanceColors(balance, goal)
  val ringPercent = goal?.ringPercent(balance)
  val states =
    listOfNotNull(
      goal?.stateLabel(ringPercent),
      if (carryover) Strings.budgetingRollsOver else null,
    )
  Chip(
    modifier =
      modifier.semantics {
        if (states.isNotEmpty()) stateDescription = states.joinToString()
      },
    colors = pill,
    size = Small,
    textStyle = TabularFigures.copy(fontSize = textSizes.smallPlus, fontWeight = Medium),
    spacing = Dimens.Small,
  ) {
    if (ringPercent != null) GoalProgressRing(percent = ringPercent, color = pill.content)
    Text(text = balance.formattedText(includeSign = true), maxLines = 1)
    if (carryover) {
      Icon(
        modifier = Modifier.size(12.dp),
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
      )
    }
  }
}

@Composable
@ReadOnlyComposable
internal fun balanceColors(balance: Amount, goal: GoalStatus? = null): ChipColors =
  when {
    balance < Zero -> ChipColors(colors.errorBackground, colors.errorText)
    goal?.isFunded == true -> ChipColors(colors.noticeBackground, goal.color())
    goal != null -> ChipColors(colors.warningBackground, goal.color())
    balance > Zero -> ChipColors(colors.noticeBackground, colors.noticeText)
    else -> ChipColors(colors.pillBackground, colors.pillText)
  }

/** Keep in sync with [budgetTable] */
@Composable
internal fun ShimmerBudgetTable(modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)
  // Labels and names take the ambient line height, amounts only their own font's
  val ambient = LocalTextStyle.current
  val header = ambient.copy(fontSize = textSizes.smallPlus)
  val group = ambient.copy(fontSize = textSizes.medium, fontWeight = SemiBold)
  val name = ambient.copy(fontSize = textSizes.medium)
  val amount = TabularFigures.copy(fontSize = textSizes.medium)
  val pill = TabularFigures.copy(fontSize = textSizes.smallPlus, fontWeight = Medium)

  Column(modifier = modifier.fillMaxWidth()) {
    ShimmerSummaryCard(shimmer, modifier = Modifier.padding(bottom = Dimens.Large))

    TableRow(
      modifier = Modifier.background(colors.tableHeaderBackground, TopShape).shimmer(shimmer),
      height = BudgetDS.headerHeight,
    ) {
      ShimmerCells(header, header, nameWidth = 56.dp, valueWidth = 48.dp, balanceWidth = 48.dp)
    }

    ShimmerGroupWidths.fastForEach { widths ->
      ShimmerGroupRow(shimmer, group, amount, widths.name)
      widths.categories.fastForEach { nameWidth ->
        ShimmerCategoryRow(shimmer) {
          ShimmerCells(name, amount, nameWidth = nameWidth, valueWidth = 56.dp, balanceWidth = null)
          Box(modifier = Modifier.width(BudgetDS.balanceWidth), contentAlignment = CenterEnd) {
            ShimmerChip(pill, Modifier.width(48.dp), size = Small)
          }
        }
      }
    }

    TableRow(
      modifier =
        Modifier.padding(top = Dimens.Huge)
          .background(colors.tableHeaderBackground, TopShape)
          .shimmer(shimmer),
      height = BudgetDS.headerHeight,
    ) {
      Spacer(modifier = Modifier.weight(1f))
      ShimmerCells(header, header, nameWidth = null, valueWidth = 56.dp, balanceWidth = 56.dp)
    }
    ShimmerGroupRow(shimmer, group, amount, nameWidth = 64.dp)
    ShimmerIncomeWidths.fastForEach { nameWidth ->
      ShimmerCategoryRow(shimmer) {
        ShimmerCells(name, amount, nameWidth = nameWidth, valueWidth = 56.dp, balanceWidth = 64.dp)
      }
    }
  }
}

@Composable
private fun ShimmerSummaryCard(shimmer: Shimmer, modifier: Modifier = Modifier) {
  val small = LocalTextStyle.current.copy(fontSize = textSizes.smallPlus)
  Row(
    modifier = modifier.fillMaxWidth().card(colors).padding(Dimens.VeryLarge).shimmer(shimmer),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = CenterVertically,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
      ShimmerLine(small, Modifier.width(96.dp))
      ShimmerLine(typography.headlineSmall, Modifier.width(88.dp))
    }
    Column(
      horizontalAlignment = Alignment.End,
      verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
    ) {
      repeat(times = 2) { ShimmerLine(small, Modifier.width(112.dp)) }
    }
  }
}

@Composable
private fun ShimmerGroupRow(
  shimmer: Shimmer,
  nameStyle: TextStyle,
  amountStyle: TextStyle,
  nameWidth: Dp,
) =
  Column(modifier = Modifier.fillMaxWidth().background(colors.tableRowHeaderBackground)) {
    HorizontalDivider()
    TableRow(modifier = Modifier.shimmer(shimmer), height = BudgetDS.headerHeight) {
      ShimmerBlock(Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(Dimens.Medium))
      ShimmerCells(
        nameStyle,
        amountStyle,
        nameWidth = nameWidth,
        valueWidth = 64.dp,
        balanceWidth = 48.dp,
      )
    }
  }

@Composable
private fun ShimmerCategoryRow(shimmer: Shimmer, content: @Composable RowScope.() -> Unit) =
  Column(modifier = Modifier.fillMaxWidth().background(colors.background)) {
    HorizontalDivider()
    TableRow(
      modifier = Modifier.padding(start = CategoryInset).shimmer(shimmer),
      height = BudgetDS.rowHeight,
      content = content,
    )
  }

// Null widths leave that cell out
@Composable
private fun RowScope.ShimmerCells(
  nameStyle: TextStyle,
  amountStyle: TextStyle,
  nameWidth: Dp?,
  valueWidth: Dp,
  balanceWidth: Dp?,
) {
  if (nameWidth != null) {
    Box(modifier = Modifier.weight(1f)) { ShimmerLine(nameStyle, Modifier.width(nameWidth)) }
  }
  Box(modifier = Modifier.width(BudgetDS.valueWidth), contentAlignment = CenterEnd) {
    ShimmerLine(amountStyle, Modifier.width(valueWidth))
  }
  if (balanceWidth != null) {
    Box(modifier = Modifier.width(BudgetDS.balanceWidth), contentAlignment = CenterEnd) {
      ShimmerLine(amountStyle, Modifier.width(balanceWidth))
    }
  }
}

private value class ShimmerGroup(val name: Dp, val categories: ImmutableList<Dp>)

private val ShimmerGroupWidths =
  persistentListOf(
    ShimmerGroup(name = 48.dp, categories = persistentListOf(40.dp, 56.dp, 48.dp)),
    ShimmerGroup(name = 40.dp, categories = persistentListOf(64.dp, 72.dp, 60.dp)),
    ShimmerGroup(name = 72.dp, categories = persistentListOf(32.dp, 52.dp)),
  )

private val ShimmerIncomeWidths = persistentListOf(48.dp, 72.dp)

internal val TabularFigures: TextStyle
  @Composable @ReadOnlyComposable get() = TextStyle(fontFamily = fontFamily).tabular()

internal val TopShape = CardShape.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
private val CategoryInset = BudgetDS.categoryIndent - BudgetDS.rowPadding
internal const val HIDDEN_ALPHA = 0.5f
