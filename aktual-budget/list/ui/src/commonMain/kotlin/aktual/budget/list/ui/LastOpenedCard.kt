package aktual.budget.list.ui

import aktual.budget.list.vm.BudgetOwner
import aktual.budget.model.Budget
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RounderCardShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun LastOpenedCard(
  budget: Budget,
  owner: BudgetOwner?,
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) =
  CardRow(
    modifier = modifier.fillMaxWidth(),
    shape = RounderCardShape,
    contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 12.dp, bottom = 12.dp),
    onClick = { onAction(Open(budget)) },
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = Strings.listBudgetsLastOpened,
        style = typography.labelMedium,
        color = colors.pageTextPositive,
      )
      Text(
        modifier = Modifier.padding(top = 2.dp),
        text = budget.name,
        style = typography.bodyLarge,
        color = colors.pageText,
        maxLines = 1,
        overflow = Ellipsis,
      )
      BudgetMeta(budget = budget, owner = owner)
    }

    BudgetInlineAction(budget = budget, onAction = onAction)

    AktualIconButton(
      imageVector = AktualIcons.CheveronRight,
      contentDescription = Strings.listBudgetsOpen,
      kind = Bare,
      onClick = { onAction(Open(budget)) },
    )
  }

@Preview
@Composable
private fun PreviewLastOpenedCard(
  @PreviewParameter(LastOpenedCardProvider::class) params: ColorParams<Budget>,
) = PreviewWithColorParams(params) { LastOpenedCard(budget = this, owner = null, onAction = {}) }

private class LastOpenedCardProvider :
  ColorParamsProvider<Budget>(PreviewBudgetSynced, PreviewBudgetLocal, PreviewBudgetDetached)
