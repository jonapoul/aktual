package aktual.budget.reports.ui.dashboard

import aktual.budget.model.DashboardView
import aktual.budget.reports.ui.Action
import aktual.budget.reports.ui.Action.CreatePage
import aktual.budget.reports.ui.Action.DeletePage
import aktual.budget.reports.ui.Action.RenamePage
import aktual.budget.reports.vm.dashboard.DashboardPage
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.icons.ViewList
import aktual.core.icons.ViewTile
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Sort
import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualAlertDialogContent
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

private enum class PageDialog {
  Create,
  Rename,
  Delete,
}

// Acts on the selected page. Upstream refuses to delete the last one
@Composable
internal fun DashboardMenu(
  page: DashboardPage?,
  canDelete: Boolean,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
  canReorder: Boolean = false,
  onReorder: () -> Unit = {},
  // Null where the screen is too narrow for the grid
  view: DashboardView? = null,
  onViewChange: (DashboardView) -> Unit = {},
) {
  var expanded by remember { mutableStateOf(false) }
  var dialog by remember { mutableStateOf<PageDialog?>(null) }

  Box(modifier = modifier) {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.reportsDashboardPageMenu,
      onClick = { expanded = true },
    )

    AktualDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      DashboardMenuItems(
        hasPage = page != null,
        canDelete = canDelete,
        canReorder = canReorder,
        onClick = { clicked ->
          expanded = false
          dialog = clicked
        },
        onReorder = {
          expanded = false
          onReorder()
        },
        view = view,
        onViewChange = { newView ->
          expanded = false
          onViewChange(newView)
        },
      )
    }
  }

  val onDismiss = { dialog = null }
  when (dialog) {
    null -> Unit

    Create ->
      NameDialog(
        title = Strings.reportsDashboardNewPage,
        placeholder = Strings.reportsDashboardPageName,
        confirmText = Strings.commonCreate,
        onConfirm = { name ->
          dialog = null
          onAction(CreatePage(name))
        },
        onDismiss = onDismiss,
      )

    Rename ->
      if (page != null) {
        NameDialog(
          title = Strings.reportsDashboardRenamePage,
          placeholder = Strings.reportsDashboardPageName,
          confirmText = Strings.commonSave,
          initialName = page.name,
          onConfirm = { name ->
            dialog = null
            onAction(RenamePage(page.id, name))
          },
          onDismiss = onDismiss,
        )
      }

    Delete ->
      if (page != null) {
        AktualAlertDialog(onDismissRequest = onDismiss) {
          DeletePageDialogContent(
            page = page,
            onConfirm = {
              dialog = null
              onAction(DeletePage(page.id))
            },
            onDismiss = onDismiss,
          )
        }
      }
  }
}

@Composable
private fun DashboardMenuItems(
  hasPage: Boolean,
  canDelete: Boolean,
  onClick: (PageDialog) -> Unit,
  canReorder: Boolean = false,
  onReorder: () -> Unit = {},
  view: DashboardView? = null,
  onViewChange: (DashboardView) -> Unit = {},
) {
  AktualDropdownMenuItem(
    text = Strings.reportsDashboardNewPage,
    leadingIcon = AktualIcons.Add,
    onClick = { onClick(Create) },
  )

  if (hasPage) {
    AktualDropdownMenuItem(
      text = Strings.reportsDashboardRenamePage,
      leadingIcon = AktualIcons.Pencil1,
      onClick = { onClick(Rename) },
    )
  }

  if (canReorder) {
    AktualDropdownMenuItem(
      text = Strings.reportsDashboardReorder,
      leadingIcon = MaterialIcons.Sort,
      onClick = onReorder,
    )
  }

  when (view) {
    null -> Unit
    Grid ->
      AktualDropdownMenuItem(
        text = Strings.reportsDashboardShowAsList,
        leadingIcon = AktualIcons.ViewList,
        onClick = { onViewChange(Rows) },
      )
    Rows ->
      AktualDropdownMenuItem(
        text = Strings.reportsDashboardShowAsGrid,
        leadingIcon = AktualIcons.ViewTile,
        onClick = { onViewChange(Grid) },
      )
  }

  if (hasPage && canDelete) {
    AktualDropdownMenuItem(
      text = Strings.reportsDashboardDeletePage,
      leadingIcon = AktualIcons.Trash,
      color = colors.errorText,
      onClick = { onClick(Delete) },
    )
  }
}

@Composable
private fun DeletePageDialogContent(
  page: DashboardPage,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) =
  AktualAlertDialogContent(
    title = Strings.commonDeleteTitle(page.displayName()),
    highlight = colors.errorText,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onDismiss)
      DialogTextButton(
        kind = Destructive,
        text = Strings.commonDelete,
        onClick = onConfirm,
      )
    },
    content = { Text(Strings.reportsDashboardDeletePageMessage) },
  )

@Preview
@Composable
private fun PreviewDashboardMenuItems(
  @PreviewParameter(DashboardMenuItemsProvider::class) params: ColorParams<Boolean>,
) =
  PreviewWithColorParams(params) {
    Column(Modifier.width(IntrinsicSize.Max).background(colors.menuBackground)) {
      DashboardMenuItems(
        hasPage = true,
        canDelete = params.data,
        canReorder = params.data,
        onClick = {},
        view = if (params.data) DashboardView.Grid else DashboardView.Rows,
      )
    }
  }

@Preview
@Composable
private fun PreviewDeletePageDialog(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    DeletePageDialogContent(page = PREVIEW_PAGES.first(), onConfirm = {}, onDismiss = {})
  }

private class DashboardMenuItemsProvider : ColorParamsProvider<Boolean>(true, false)
