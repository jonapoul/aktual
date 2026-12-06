package aktual.budget.tags.ui.list

import aktual.budget.tags.vm.list.TagItem
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.icons.Trash
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Chip
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RowShape
import aktual.core.ui.ShimmerChip
import aktual.core.ui.ShimmerLine
import aktual.core.ui.SwipeAction
import aktual.core.ui.SwipeToReveal
import aktual.core.ui.TagChip
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.rememberHighlighted
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun TagItem(
  tag: TagItem,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<ListTagsAction>,
  modifier: Modifier = Modifier,
  query: String = "",
) {
  val deleteBackground = colors.errorText
  SwipeToReveal(
    actions =
      persistentListOf(
        SwipeAction(
          text = if (tag.hidden) Strings.tagsUnhide else Strings.tagsHide,
          icon = if (tag.hidden) AktualIcons.ViewShow else AktualIcons.ViewHide,
          background = lerp(colors.background, Black, fraction = 0.1f),
          foreground = colors.tableText,
          onClick = {
            onOpenChange(false)
            onAction(SetHidden(tag, hidden = !tag.hidden))
          },
        ),
        SwipeAction(
          text = Strings.commonDelete,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = deleteBackground.contrastingTextColor(),
          onClick = { onAction(DeleteTag(tag.id)) },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) {
    TagItemRow(tag = tag, query = query, onAction = onAction)
  }
}

/** Keep in sync with [TagItemRow] */
@Composable
internal fun ShimmerTagItem(modifier: Modifier = Modifier) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RowShape)
        .background(colors.background, RowShape)
        .border(Hairline, colors.border, RowShape)
        .padding(ListTagsDS.itemPadding)
        .shimmer(rememberShimmer(Window)),
    verticalArrangement = Arrangement.spacedBy(ListTagsDS.itemContentSpacing),
  ) {
    ShimmerChip(typography.bodyMedium, Modifier.width(ListTagsDS.shimmerChipWidth))
    ShimmerLine(typography.bodySmall, Modifier.fillMaxWidth(fraction = 0.7f))
  }
}

/** Keep in sync with [ShimmerTagItem] */
@Composable
private fun TagItemRow(
  tag: TagItem,
  onAction: OnAction<ListTagsAction>,
  modifier: Modifier = Modifier,
  query: String = "",
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RowShape)
        .background(colors.background, RowShape)
        .border(Hairline, colors.border, RowShape)
        .clickable { onAction(EditTag(tag.id)) }
        .padding(ListTagsDS.itemPadding),
    horizontalArrangement = Arrangement.spacedBy(ListTagsDS.itemHorizontalSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f).alpha(if (tag.hidden) ListTagsDS.HIDDEN_ALPHA else 1f),
      verticalArrangement = Arrangement.spacedBy(ListTagsDS.itemContentSpacing),
    ) {
      TagChip(text = rememberHighlighted("#${tag.tag}", query), color = tag.color)

      Text(
        text =
          rememberHighlighted(
            text = tag.description.ifEmpty { Strings.tagsNoDescription },
            query = if (tag.description.isEmpty()) "" else query,
          ),
        style = typography.bodySmall,
        color = if (tag.description.isEmpty()) colors.tableTextLight else colors.tableText,
        fontStyle = if (tag.description.isEmpty()) Italic else Normal,
        maxLines = 5,
        overflow = Ellipsis,
      )

      if (tag.numTransactions > 0) {
        Chip(
          text = Plurals.tagsNumTransactions(tag.numTransactions, tag.numTransactions),
          colors = ChipDefaults.colors(background = colors.pillBackgroundSelected),
          size = Small,
          textStyle = typography.bodySmall,
          onClick = { onAction(ViewTransactions(tag.id)) },
          trailingIcon = AktualIcons.CheveronRight,
        )
      }
    }
  }
}

private class TagItemProvider : ColorParamsProvider<TagItem>(TagsPreview.all)

@Preview
@Composable
private fun PreviewTagItem(
  @PreviewParameter(TagItemProvider::class) params: ColorParams<TagItem>,
) =
  PreviewWithColorParams(params) {
    TagItem(tag = this, isOpen = false, onOpenChange = {}, onAction = {})
  }

@Preview
@Composable
private fun PreviewShimmerTagItem(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { ShimmerTagItem() }
