package aktual.budget.rules.ui.list

import aktual.budget.model.Condition
import aktual.budget.model.ConditionOp
import aktual.budget.model.RuleAction
import aktual.budget.rules.domain.Rule
import aktual.budget.rules.ui.DummyNameFetcher
import aktual.budget.rules.ui.LoadingNameFetcher
import aktual.budget.rules.ui.LocalNameFetcher
import aktual.budget.rules.ui.PreviewRule1
import aktual.budget.rules.ui.PreviewRule2
import aktual.core.icons.AktualIcons
import aktual.core.icons.Trash
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SubdirectoryArrowRight
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.CardShape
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
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.isCompactWidth
import aktual.core.ui.tableRow
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun ListRulesItem(
  rule: Rule,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<ListRulesAction>,
  modifier: Modifier = Modifier,
  query: String = "",
) {
  val deleteBackground = colors.errorText
  RowActionsBox(
    name = null,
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
            onAction(Delete(rule.id))
          },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) { menuButton ->
    ListRulesItemRow(
      rule = rule,
      query = query,
      onClick = { onAction(Edit(rule.id)) },
      menuButton = menuButton,
    )
  }
}

/** Keep in sync with [ShimmerListRulesItem] */
@Composable
internal fun ListRulesItemRow(
  rule: Rule,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  query: String = "",
  menuButton: @Composable () -> Unit = { RowMenuButtonSpacer() },
) {
  val styles = rememberRuleSpanStyles()
  Row(
    modifier = modifier.ruleRow(colors, onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isCompactWidth()) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(ItemSpacing),
      ) {
        ListRulesItemConditions(rule.conditions, rule.conditionsOp, styles, query)
        ListRulesItemActions(rule.actions, styles, query)
      }
    } else {
      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Huge),
        verticalAlignment = Alignment.Top,
      ) {
        ListRulesItemConditions(
          rule.conditions,
          rule.conditionsOp,
          styles,
          query,
          Modifier.weight(1f),
        )
        ListRulesItemActions(rule.actions, styles, query, Modifier.weight(1f))
      }
    }

    menuButton()
  }
}

@Composable
private fun ListRulesItemConditions(
  conditions: ImmutableList<Condition>,
  conditionsOp: ConditionOp,
  styles: RuleSpanStyles,
  query: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.Start,
    verticalArrangement = Arrangement.spacedBy(ItemSpacing, Alignment.Top),
  ) {
    val inlineContent = rememberNameInlineContent()
    conditions.fastForEachIndexed { index, condition ->
      Box(modifier = Modifier.rulePill(colors)) {
        val prefix =
          when {
            index == 0 -> ""
            conditionsOp == Or -> "${Strings.rulesItemConditionsOr} "
            else -> "${Strings.rulesItemConditionsAnd} "
          }
        Text(
          text = rememberConditionText(prefix, condition, styles, query),
          inlineContent = inlineContent,
          overflow = Ellipsis,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun ListRulesItemActions(
  actions: ImmutableList<RuleAction>,
  styles: RuleSpanStyles,
  query: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(
      modifier = Modifier.padding(top = 3.dp).size(16.dp),
      imageVector = MaterialIcons.SubdirectoryArrowRight,
      contentDescription = null,
      tint = colors.textSecondary,
    )

    Column(
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(ItemSpacing, Alignment.Top),
    ) {
      val inlineContent = rememberNameInlineContent()
      actions.fastForEach { action ->
        Box(modifier = Modifier.rulePill(colors)) {
          Text(
            text = rememberActionText(action, styles, query),
            inlineContent = inlineContent,
            overflow = Ellipsis,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/** Keep in sync with [ListRulesItemRow] */
@Composable
internal fun ShimmerListRulesItem(modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)

  Row(
    modifier = modifier.fillMaxWidth().ruleRow(colors, onClick = null).shimmer(shimmer),
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(ItemSpacing),
    ) {
      ShimmerPill(fraction = 0.6f)
      ShimmerPill(fraction = 0.35f)
      Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Medium)) {
        Box(modifier = Modifier.size(16.dp))
        ShimmerPill(fraction = 0.45f)
      }
    }

    RowMenuButtonSpacer()
  }
}

// Same padding and text height as rulePill
@Composable
private fun ShimmerPill(fraction: Float) =
  Box(
    modifier =
      Modifier.fillMaxWidth(fraction)
        .background(colors.text, CardShape)
        .padding(horizontal = 6.dp, vertical = 3.dp),
  ) {
    Text(text = "", maxLines = 1)
  }

private fun Modifier.ruleRow(colors: Colors, onClick: (() -> Unit)?): Modifier =
  fillMaxWidth()
    .tableRow(colors)
    .clickable(enabled = onClick != null, onClick = { onClick?.invoke() })
    .padding(horizontal = Dimens.VeryLarge, vertical = Dimens.Large)

private fun Modifier.rulePill(colors: Colors): Modifier =
  clip(CardShape)
    .background(colors.pillBackgroundLight, CardShape)
    .padding(horizontal = 6.dp, vertical = 3.dp)

private val ItemSpacing = Dimens.Medium

@Preview
@Composable
private fun PreviewListRulesItem(
  @PreviewParameter(ListRulesItemProvider::class) params: ColorParams<ListRulesItemParams>,
) =
  PreviewWithColorParams(params) {
    val nameFetcher = if (isLoadingNames) LoadingNameFetcher else DummyNameFetcher
    CompositionLocalProvider(LocalNameFetcher provides nameFetcher) {
      ListRulesItem(
        rule = item,
        isOpen = isOpen,
        onOpenChange = {},
        onAction = {},
      )
    }
  }

private value class ListRulesItemParams(
  val item: Rule,
  val isOpen: Boolean = false,
  val isLoadingNames: Boolean = false,
)

private class ListRulesItemProvider :
  ColorParamsProvider<ListRulesItemParams>(
    "Rule 1" to ListRulesItemParams(item = PreviewRule1),
    "Rule 2" to ListRulesItemParams(item = PreviewRule2),
    "Open" to ListRulesItemParams(item = PreviewRule1, isOpen = true),
    "Loading names" to ListRulesItemParams(item = PreviewRule1, isLoadingNames = true),
  )

@Preview
@Composable
private fun PreviewShimmerListItem(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ShimmerListRulesItem(modifier = Modifier.fillMaxWidth())
  }
