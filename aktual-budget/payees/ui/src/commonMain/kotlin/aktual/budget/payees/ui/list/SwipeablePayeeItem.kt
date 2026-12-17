package aktual.budget.payees.ui.list

import aktual.budget.payees.vm.list.PayeeItem
import aktual.core.icons.AktualIcons
import aktual.core.icons.Bookmark
import aktual.core.icons.Merge
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowShape
import aktual.core.ui.contrastingTextColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.persistentListOf

// Transfer payees can't be deleted, favourited or merged, as upstream, so they don't swipe
@Composable
internal fun SwipeablePayeeItem(
  payee: PayeeItem,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<ListPayeesAction>,
  modifier: Modifier = Modifier,
  showLearningOff: Boolean = false,
  query: String = "",
) {
  if (payee.isTransfer) {
    PayeeItem(
      modifier = modifier,
      payee = payee,
      query = query,
      onClick = { onAction(OpenPayee(payee.id)) },
      onClickRules = { onAction(OpenRules(payee)) },
      showLearningOff = showLearningOff,
    )
    return
  }

  val deleteBackground = colors.errorText
  RowActionsBox(
    name = payee.name,
    actions =
      persistentListOf(
        RowAction(
          text = if (payee.isFavorite) Strings.payeesUnfavorite else Strings.payeesFavorite,
          icon = AktualIcons.Bookmark,
          background = colors.tableRowHeaderBackground,
          foreground = colors.tableRowHeaderText,
          onClick = {
            onOpenChange(false)
            onAction(ToggleFavorite(payee))
          },
        ),
        RowAction(
          text = Strings.commonMerge,
          icon = AktualIcons.Merge,
          background = colors.border,
          foreground = colors.tableText,
          onClick = {
            onOpenChange(false)
            onAction(StartMerge(payee))
          },
        ),
        RowAction(
          text = Strings.commonDelete,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = deleteBackground.contrastingTextColor(),
          isDestructive = true,
          onClick = {
            onOpenChange(false)
            onAction(Delete(payee))
          },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) { menuButton ->
    PayeeItem(
      payee = payee,
      menuButton = menuButton,
      query = query,
      onClick = { onAction(OpenPayee(payee.id)) },
      onClickRules = { onAction(OpenRules(payee)) },
      showLearningOff = showLearningOff,
    )
  }
}

@Preview
@Composable
private fun PreviewSwipeablePayeeItem(
  @PreviewParameter(SwipeableProvider::class) params: ColorParams<Boolean>,
) =
  PreviewWithColorParams(params) {
    SwipeablePayeeItem(
      payee = PayeesPreview.tesco,
      isOpen = this,
      onOpenChange = {},
      onAction = {},
    )
  }

private class SwipeableProvider : ColorParamsProvider<Boolean>(false, true)
