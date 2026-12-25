package aktual.budget.budgeting.ui

import aktual.budget.budgeting.vm.BudgetCategoryState
import aktual.budget.budgeting.vm.BudgetCategoryViewModel
import aktual.budget.budgeting.vm.CategoryEditViewModel
import aktual.budget.budgeting.vm.CategoryHistoryMonth
import aktual.budget.budgeting.vm.CategoryTarget
import aktual.budget.model.Amount
import aktual.budget.model.CategoryId
import aktual.core.icons.AktualIcons
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.TransactionsNavigator
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ButtonShape
import aktual.core.ui.CardColumn
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FailureScreen
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerChip
import aktual.core.ui.ShimmerLine
import aktual.core.ui.card
import aktual.core.ui.formattedText
import aktual.core.ui.hazedTopBar
import aktual.core.ui.limitContentWidth
import aktual.core.ui.padding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.stringLong
import aktual.core.ui.stringShort
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus

@Composable
internal fun BudgetCategoryScreen(
  category: CategoryId,
  month: YearMonth,
  back: BackNavigator,
  transactions: TransactionsNavigator,
  modifier: Modifier = Modifier,
  viewModel: BudgetCategoryViewModel = budgetCategoryViewModel(category, month),
  editor: CategoryEditViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val latestBack by rememberUpdatedState(back)
  val snackbars = LocalSnackbars.current

  // The snackbar host sits above the screens, so its undo stays up after a delete closes this one
  LaunchedEffect(editor) {
    editor.events.collect { event ->
      snackbars.show(key = editor) { showUpdated(onUndo = { editor.undo(event.token) }) }
      if (event is Deleted) latestBack()
    }
  }

  BudgetCategoryScaffold(
    modifier = modifier,
    state = state,
    onBack = back::invoke,
    onSelect = viewModel::select,
    onViewTransactions = { selected -> transactions(category, selected) },
    onHide = viewModel::setHidden,
    onRename = { name -> editor.startRename(CategoryTarget.Category(category, name)) },
    onDelete = { name -> editor.startDelete(CategoryTarget.Category(category, name)) },
  )

  val dialog by editor.dialog.collectAsStateWithLifecycle()
  dialog?.let { CategoryEditDialog(dialog = it, onAction = editor::onAction) }
}

@Composable
private fun budgetCategoryViewModel(category: CategoryId, month: YearMonth) =
  assistedMetroViewModel<BudgetCategoryViewModel, BudgetCategoryViewModel.Factory>(
    key = "$category-$month",
  ) {
    create(category, month)
  }

@Composable
internal fun BudgetCategoryScaffold(
  state: BudgetCategoryState,
  onBack: () -> Unit,
  onSelect: (YearMonth) -> Unit,
  onViewTransactions: (YearMonth) -> Unit,
  onHide: (hide: Boolean) -> Unit,
  onRename: (name: String) -> Unit,
  onDelete: (name: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val scroll = rememberScrollState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scroll),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton(onClick = onBack) },
        title = {
          if (state == Loading) {
            ShimmerTitle()
            return@AktualTopAppBar
          }
          val loaded = state as? Loaded
          Column {
            Text(
              text = loaded?.name ?: Strings.commonBudget,
              maxLines = 1,
              overflow = Ellipsis,
            )
            val subtitle =
              listOfNotNull(
                  loaded?.group?.takeIf { it.isNotEmpty() },
                  Strings.budgetingCategoryHidden.takeIf { loaded?.isHidden == true },
                )
                .joinToString()
            if (subtitle.isNotEmpty()) {
              Text(
                text = subtitle,
                fontSize = textSizes.smallPlus,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = Ellipsis,
              )
            }
          }
        },
        actions = {
          val loaded = state as? Loaded
          if (loaded != null) {
            CategoryMenu(
              isHidden = loaded.isHidden,
              // A category in a hidden group follows its group, as upstream
              canHide = !loaded.isGroupHidden,
              onHide = onHide,
              onRename = { onRename(loaded.name) },
              onDelete = { onDelete(loaded.name) },
            )
          }
        },
      )
    },
  ) { innerPadding ->
    val contentModifier =
      Modifier.fillMaxSize()
        .verticalScrollWithBar(scroll, innerPadding)
        .padding(innerPadding)
        .limitContentWidth()
        .padding(horizontal = Dimens.ScreenPadding)
        .padding(top = Dimens.ScreenPadding)

    Box {
      PageBackground()

      when (state) {
        Loading -> ShimmerCategory(modifier = contentModifier)

        Failed ->
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.budgetingCategoryFailure,
            reason = null,
            action = null,
          )

        is Loaded ->
          Column(
            modifier = contentModifier,
            verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
          ) {
            state.selectedMonth?.let { selected ->
              MonthCard(month = selected, isIncome = state.isIncome)
            }

            HistoryCard(state = state, onSelect = onSelect)

            AktualButton(
              kind = Primary,
              modifier = Modifier.fillMaxWidth(),
              text = Strings.commonViewTransactions,
              onClick = { onViewTransactions(state.selected) },
            )

            BottomSpacing()
          }
      }
    }
  }
}

@Composable
private fun CategoryMenu(
  isHidden: Boolean,
  canHide: Boolean,
  onHide: (hide: Boolean) -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    AktualIconButton(
      modifier = Modifier.testTag(BudgetTags.CategoryMenu),
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.budgetingCategoryMenu,
      onClick = { expanded = true },
    )
    AktualDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      AktualDropdownMenuItem(
        text = Strings.budgetingCategoryRename,
        leadingIcon = AktualIcons.Pencil1,
        onClick = {
          expanded = false
          onRename()
        },
      )
      if (canHide) {
        AktualDropdownMenuItem(
          text = if (isHidden) Strings.budgetingCategoryUnhide else Strings.budgetingCategoryHide,
          leadingIcon = if (isHidden) AktualIcons.ViewShow else AktualIcons.ViewHide,
          onClick = {
            expanded = false
            onHide(!isHidden)
          },
        )
      }
      AktualDropdownMenuItem(
        text = Strings.budgetingCategoryDelete,
        leadingIcon = AktualIcons.Trash,
        color = colors.errorText,
        onClick = {
          expanded = false
          onDelete()
        },
      )
    }
  }
}

@Composable
private fun MonthCard(
  month: CategoryHistoryMonth,
  isIncome: Boolean,
  modifier: Modifier = Modifier,
) {
  CardColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = CategoryDS.cardPadding,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = month.month.stringLong(),
      fontSize = textSizes.mediumPlus,
      fontWeight = SemiBold,
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Figure(label = Strings.commonBudgeted, amount = month.budgeted)
      Figure(
        label = if (isIncome) Strings.budgetingColumnReceived else Strings.commonSpent,
        amount = month.spent,
      )
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = Strings.commonBalance,
          fontSize = textSizes.smallPlus,
          color = colors.textTertiary,
        )
        BalancePill(
          balance = month.balance,
          carryover = month.carryover,
          goal =
            month.goal?.status(
              budgeted = month.budgeted,
              balance = if (isIncome) month.spent else month.balance,
            ),
        )
      }
    }
  }
}

@Composable
private fun Figure(label: String, amount: Amount, modifier: Modifier = Modifier) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(text = label, fontSize = textSizes.smallPlus, color = colors.textTertiary)
    Text(
      text = amount.formattedText(),
      fontSize = textSizes.large,
      fontWeight = Medium,
      style = TabularFigures,
    )
  }
}

// Budgeted and spent side by side per month, with the balance as a dot. Tapping a month shows it
@Composable
private fun HistoryCard(
  state: BudgetCategoryState.Loaded,
  onSelect: (YearMonth) -> Unit,
  modifier: Modifier = Modifier,
) {
  CardColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = CategoryDS.cardPadding,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = Strings.budgetingCategoryHistory,
      fontSize = textSizes.mediumPlus,
      fontWeight = SemiBold,
    )

    Legend(isIncome = state.isIncome)

    HistoryChart(
      modifier = Modifier.fillMaxWidth().height(CategoryDS.chartHeight),
      history = state.history,
      selected = state.selected,
      onSelect = onSelect,
    )

    Row(modifier = Modifier.fillMaxWidth()) {
      for (point in state.history) {
        val isSelected = point.month == state.selected
        val label = Strings.budgetingCategorySelectMonth(point.month.stringLong())
        Text(
          modifier =
            Modifier.weight(1f).semantics {
              role = Tab
              selected = isSelected
              contentDescription = label
              onClick {
                onSelect(point.month)
                true
              }
            },
          text = point.month.stringShort().take(MONTH_LABEL_LENGTH),
          fontSize = textSizes.small,
          fontWeight = if (isSelected) SemiBold else Normal,
          color = if (isSelected) colors.text else colors.textTertiary,
          textAlign = Center,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun Legend(isIncome: Boolean, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = CenterVertically,
  ) {
    LegendItem(color = colors.accentText, label = Strings.commonBudgeted)
    LegendItem(
      color = colors.textTertiary,
      label = if (isIncome) Strings.budgetingColumnReceived else Strings.commonSpent,
    )
    LegendItem(color = colors.noticeText, label = Strings.commonBalance)
  }
}

@Composable
private fun LegendItem(color: Color, label: String) {
  Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = CenterVertically) {
    Spacer(modifier = Modifier.size(8.dp).background(color, CircleShape))
    Text(text = label, fontSize = textSizes.small, color = colors.textTertiary)
  }
}

@Composable
private fun HistoryChart(
  history: ImmutableList<CategoryHistoryMonth>,
  selected: YearMonth,
  onSelect: (YearMonth) -> Unit,
  modifier: Modifier = Modifier,
) {
  val budgetedColor = colors.accentText
  val spentColor = colors.textTertiary
  val highlight = colors.backgroundHover
  val axis = colors.border
  val positive = colors.noticeText
  val negative = colors.errorText

  Canvas(
    modifier =
      modifier.pointerInput(history) {
        detectTapGestures { offset ->
          val slot = size.width / history.size.coerceAtLeast(1)
          history.getOrNull((offset.x / slot).toInt())?.let { onSelect(it.month) }
        }
      },
  ) {
    if (history.isEmpty()) return@Canvas
    val top = history.maxOf {
      maxOf(it.budgeted.cents(), abs(it.spent.cents()), it.balance.cents())
    }
    val bottom = minOf(0L, history.minOf { it.balance.cents() })
    val range = (top - bottom).coerceAtLeast(1L).toFloat()
    fun y(cents: Long) = size.height * (top - cents) / range
    val zero = y(0L)
    val slot = size.width / history.size
    val barWidth = slot * BAR_FRACTION
    val radius = CornerRadius(2.dp.toPx())

    history.forEachIndexed { index, point ->
      val left = slot * index
      if (point.month == selected) {
        drawRoundRect(highlight, Offset(left, 0f), Size(slot, size.height), radius)
      }

      val budgetedTop = y(point.budgeted.cents().coerceAtLeast(0L))
      val spentTop = y(abs(point.spent.cents()))
      val start = left + (slot - barWidth * 2) / 2
      drawRoundRect(
        color = budgetedColor,
        topLeft = Offset(start, budgetedTop),
        size = Size(barWidth, zero - budgetedTop),
        cornerRadius = radius,
      )
      drawRoundRect(
        color = spentColor,
        topLeft = Offset(start + barWidth, spentTop),
        size = Size(barWidth, zero - spentTop),
        cornerRadius = radius,
      )

      val balance = point.balance.cents()
      drawCircle(
        color = if (balance < 0) negative else positive,
        radius = 3.dp.toPx(),
        center = Offset(left + slot / 2, y(balance)),
      )
    }

    drawLine(axis, Offset(0f, zero), Offset(size.width, zero), strokeWidth = 1.dp.toPx())
  }
}

// Keep in sync with MonthCard, HistoryCard and the button below them
@Composable
private fun ShimmerCategory(modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)
  // The labels and titles take the ambient line height, the figures only their own font's
  val ambient = LocalTextStyle.current
  val title = ambient.copy(fontSize = textSizes.mediumPlus, fontWeight = SemiBold)
  val label = ambient.copy(fontSize = textSizes.smallPlus)
  val figure = TabularFigures.copy(fontSize = textSizes.large, fontWeight = Medium)
  val small = ambient.copy(fontSize = textSizes.small)

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
    Column(
      modifier =
        Modifier.fillMaxWidth().card(colors).padding(CategoryDS.cardPadding).shimmer(shimmer),
      verticalArrangement = Arrangement.spacedBy(Dimens.Large),
    ) {
      ShimmerLine(title, Modifier.width(112.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        repeat(times = 2) {
          Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
            ShimmerLine(label, Modifier.width(56.dp))
            ShimmerLine(figure, Modifier.width(72.dp))
          }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
          ShimmerLine(label, Modifier.width(56.dp))
          ShimmerChip(
            TabularFigures.copy(fontSize = textSizes.smallPlus),
            Modifier.width(64.dp),
            Small,
          )
        }
      }
    }

    Column(
      modifier =
        Modifier.fillMaxWidth().card(colors).padding(CategoryDS.cardPadding).shimmer(shimmer),
      verticalArrangement = Arrangement.spacedBy(Dimens.Large),
    ) {
      ShimmerLine(title, Modifier.width(64.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
        repeat(times = 3) { ShimmerLine(small, Modifier.width(64.dp)) }
      }
      ShimmerBlock(Modifier.fillMaxWidth().height(CategoryDS.chartHeight))
      ShimmerLine(small, Modifier.fillMaxWidth())
    }

    // An invisible button gives the bar its height
    Box(modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}.shimmer(shimmer)) {
      AktualButton(
        modifier = Modifier.fillMaxWidth().alpha(0f),
        text = Strings.commonViewTransactions,
        isEnabled = false,
        onClick = {},
      )
      ShimmerBlock(modifier = Modifier.matchParentSize(), shape = ButtonShape)
    }

    BottomSpacing()
  }
}

@Composable
private fun ShimmerTitle(modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)
  val style = LocalTextStyle.current
  Column(modifier = modifier.shimmer(shimmer)) {
    ShimmerLine(style, Modifier.width(112.dp))
    ShimmerLine(style.copy(fontSize = textSizes.smallPlus), Modifier.width(72.dp))
  }
}

private fun Amount.cents(): Long = toLong()

private const val BAR_FRACTION = 0.3f
private const val MONTH_LABEL_LENGTH = 3

private object CategoryDS {
  val cardPadding = 12.dp.padding
  val chartHeight = 160.dp
}

private val PREVIEW_MONTH = YearMonth(2026, 10)
private val PREVIEW_EARLIER_MONTH = YearMonth(2026, 7)
private val PREVIEW_BUDGETED = Amount(35_000L)
private val PREVIEW_SPENT =
  listOf(31_000L, 28_500L, 36_200L, 33_000L, 29_900L, 41_000L, 34_400L, 30_100L, 35_000L, 27_800L)

private val PREVIEW_HISTORY =
  PREVIEW_SPENT.mapIndexed { index, spent ->
      CategoryHistoryMonth(
        month = PREVIEW_MONTH.minus(PREVIEW_SPENT.lastIndex - index, MONTH),
        budgeted = PREVIEW_BUDGETED,
        spent = -Amount(spent),
        balance = PREVIEW_BUDGETED - Amount(spent),
        carryover = index == 0,
      )
    }
    .toImmutableList()

internal val PREVIEW_CATEGORY =
  BudgetCategoryState.Loaded(
    type = Envelope,
    name = "Groceries",
    group = "Food",
    isIncome = false,
    isHidden = false,
    isGroupHidden = false,
    selected = PREVIEW_MONTH,
    current = PREVIEW_MONTH,
    history = PREVIEW_HISTORY,
  )

private class BudgetCategoryStateProvider :
  ColorParamsProvider<BudgetCategoryState>(
    "Envelope" to PREVIEW_CATEGORY,
    "Tracking" to PREVIEW_CATEGORY.copy(type = Tracking, selected = PREVIEW_EARLIER_MONTH),
    "One month" to PREVIEW_CATEGORY.copy(history = persistentListOf(PREVIEW_HISTORY.last())),
    "Hidden" to PREVIEW_CATEGORY.copy(isHidden = true),
    "Loading" to Loading,
    "Failed" to Failed,
  )

@PortraitPreview
@Composable
private fun PreviewBudgetCategory(
  @PreviewParameter(BudgetCategoryStateProvider::class) params: ColorParams<BudgetCategoryState>,
) =
  PreviewWithColorParams(params) {
    BudgetCategoryScaffold(
      state = this,
      onBack = {},
      onSelect = {},
      onViewTransactions = {},
      onHide = {},
      onRename = {},
      onDelete = {},
    )
  }
