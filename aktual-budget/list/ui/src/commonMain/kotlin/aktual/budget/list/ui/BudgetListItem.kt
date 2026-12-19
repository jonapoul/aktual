package aktual.budget.list.ui

import aktual.budget.list.vm.BudgetOwner
import aktual.budget.model.Budget
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.RowShape
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.rememberHighlighted
import aktual.theme.Colors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.persistentListOf

/** Keep in sync with [ShimmerBudgetListItem] */
@Composable
internal fun BudgetListItem(
  budget: Budget,
  owner: BudgetOwner?,
  query: String,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) {
  val deleteBackground = colors.errorText
  RowActionsBox(
    name = budget.name,
    actions =
      persistentListOf(
        RowAction(
          text = Strings.commonDelete,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = deleteBackground.contrastingTextColor(),
          isDestructive = true,
          onClick = {
            onOpenChange(false)
            onAction(Delete(budget))
          },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) { menuButton ->
    BudgetListItemRow(
      budget = budget,
      owner = owner,
      query = query,
      onClick = { if (isOpen) onOpenChange(false) else onAction(Open(budget)) },
      onAction = onAction,
      menuButton = menuButton,
    )
  }
}

@Composable
private fun BudgetListItemRow(
  budget: Budget,
  owner: BudgetOwner?,
  query: String,
  onClick: () -> Unit,
  onAction: OnAction<ListBudgetsAction>,
  menuButton: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  CardRow(
    modifier = modifier.fillMaxWidth().heightIn(min = RowMinHeight),
    shape = RowShape,
    contentPadding = RowPadding,
    onClick = onClick,
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
    verticalAlignment = CenterVertically,
  ) {
    BudgetStatusIcon(budget = budget)

    Column(modifier = Modifier.weight(1f).padding(start = Dimens.Large)) {
      Text(
        text = rememberHighlighted(budget.name, query),
        style = NameStyle,
        color = colors.pageText,
        maxLines = 1,
        overflow = Ellipsis,
      )

      BudgetMeta(budget = budget, owner = owner)
    }

    BudgetInlineAction(budget = budget, onAction = onAction)

    Icon(
      modifier = Modifier.size(ChevronSize),
      imageVector = AktualIcons.CheveronRight,
      contentDescription = null,
      tint = colors.pageTextLight,
    )

    menuButton()
  }
}

@Composable
internal fun ShimmerBudgetList(numLoadingItems: Int, modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
    repeat(numLoadingItems) { ShimmerBudgetListItem(shimmer) }
  }
}

/** Keep in sync with [BudgetListItem] */
@Composable
private fun ShimmerBudgetListItem(shimmer: Shimmer, modifier: Modifier = Modifier) {
  CardRow(
    modifier = modifier.fillMaxWidth().heightIn(min = RowMinHeight),
    shape = RowShape,
    contentPadding = RowPadding,
    verticalAlignment = CenterVertically,
  ) {
    Row(modifier = Modifier.weight(1f).shimmer(shimmer), verticalAlignment = CenterVertically) {
      ShimmerBlock(modifier = Modifier.size(StatusIconSize), shape = CircleShape)
      Column(modifier = Modifier.weight(1f).padding(start = Dimens.Large + Dimens.Medium)) {
        ShimmerLine(style = NameStyle, modifier = Modifier.fillMaxWidth(fraction = 0.55f))
        ShimmerLine(
          style = typography.bodySmall,
          modifier = Modifier.padding(top = 2.dp).fillMaxWidth(fraction = 0.35f),
        )
      }
    }

    RowMenuButtonSpacer()
  }
}

private val RowMinHeight = 64.dp
private val RowPadding = PaddingValues(horizontal = Dimens.VeryLarge, vertical = Dimens.Large)
private val ChevronSize = 20.dp

internal val NameStyle
  @Composable @ReadOnlyComposable get() = typography.bodyLarge.copy(fontWeight = W600)

@Preview
@Composable
private fun PreviewBudgetListItem(
  @PreviewParameter(BudgetListItemProvider::class) params: ColorParams<BudgetListItemParams>,
) =
  PreviewWithColorParams(params) {
    BudgetListItem(
      modifier = width?.let { w -> Modifier.width(w) } ?: Modifier.fillMaxWidth(),
      budget = budget,
      owner = owner,
      query = "",
      isOpen = false,
      onOpenChange = {},
      onAction = {},
    )
  }

private value class BudgetListItemParams(
  val budget: Budget,
  val width: Dp? = null,
  val owner: BudgetOwner? = null,
)

private class BudgetListItemProvider :
  ColorParamsProvider<BudgetListItemParams>(
    "Synced" to BudgetListItemParams(PreviewBudgetSynced),
    "Narrow" to BudgetListItemParams(PreviewBudgetSynced, width = 300.dp),
    "Local" to BudgetListItemParams(PreviewBudgetLocal),
    "Detached" to BudgetListItemParams(PreviewBudgetDetached),
    "Broken" to BudgetListItemParams(PreviewBudgetBroken),
    "Remote" to BudgetListItemParams(PreviewBudgetRemote, owner = BudgetOwner.Named("Sam Lee")),
    "Needs key" to BudgetListItemParams(PreviewBudgetNeedsKey),
  )

@Preview(widthDp = 800)
@Composable
private fun PreviewShimmerVsReal(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      ShimmerBudgetList(numLoadingItems = 1, modifier = Modifier.weight(1f))
      BudgetListItem(
        modifier = Modifier.weight(1f),
        budget = PreviewBudgetSynced,
        owner = null,
        query = "",
        isOpen = false,
        onOpenChange = {},
        onAction = {},
      )
    }
  }
