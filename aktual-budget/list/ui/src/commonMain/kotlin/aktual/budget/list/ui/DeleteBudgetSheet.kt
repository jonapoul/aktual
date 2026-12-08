package aktual.budget.list.ui

import aktual.budget.list.vm.DeletingState
import aktual.budget.list.vm.isDeletableFromServer
import aktual.budget.list.vm.isOnDevice
import aktual.budget.model.Budget
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RounderCardShape
import aktual.core.ui.radioButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun DeleteBudgetSheet(
  budget: Budget,
  serverName: String,
  deletingState: DeletingState,
  onDelete: (DeleteTarget) -> Unit,
  onDismiss: () -> Unit,
) =
  AktualModalBottomSheet(onDismissRequest = onDismiss) {
    DeleteBudgetSheetContent(
      budget = budget,
      serverName = serverName,
      isDeleting = deletingState is Active,
      onDelete = onDelete,
      onCancel = onDismiss,
    )
  }

internal enum class DeleteTarget {
  Local,
  Remote,
  None,
}

@Composable
private fun DeleteBudgetSheetContent(
  budget: Budget,
  serverName: String,
  isDeleting: Boolean,
  onDelete: (DeleteTarget) -> Unit,
  onCancel: () -> Unit,
) {
  val canDeleteLocal = budget.isOnDevice
  val canDeleteRemote = budget.isDeletableFromServer
  var target by rememberSaveable(budget) { mutableStateOf<DeleteTarget>(None) }
  val localTitle =
    if (canDeleteRemote) Strings.listBudgetsDeleteLocal else Strings.listBudgetsDeleteLocalOnly
  val remoteTitle =
    if (canDeleteLocal) Strings.listBudgetsDeleteEverywhere else Strings.listBudgetsDeleteServer
  val confirmText =
    when (target) {
      None -> Strings.commonDelete
      Local -> Strings.listBudgetsDeleteConfirmLocal
      Remote -> Strings.listBudgetsDeleteConfirmServer
    }

  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    Text(text = Strings.commonDeleteTitle(budget.name), style = typography.headlineSmall)

    val groupDescription = Strings.listBudgetsDeleteWhere
    Column(
      modifier = Modifier.selectableGroup().semantics { contentDescription = groupDescription },
      verticalArrangement = Arrangement.spacedBy(Dimens.Large),
    ) {
      if (canDeleteLocal) {
        DeleteOption(
          title = localTitle,
          hint = localHint(budget, serverName),
          isSelected = target == Local,
          onClick = { target = Local },
        )
      }

      if (canDeleteRemote) {
        DeleteOption(
          title = remoteTitle,
          hint = Strings.listBudgetsDeleteServerHint,
          isSelected = target == Remote,
          onClick = { target = Remote },
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
    ) {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.commonCancel,
        variant = Secondary,
        onClick = onCancel,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        kind = Destructive,
        text = confirmText,
        isLoading = isDeleting,
        isEnabled = target != None,
        onClick = { onDelete(target) },
      )
    }
  }
}

@Composable
private fun localHint(budget: Budget, serverName: String): String =
  when (budget) {
    is Broken -> Strings.listBudgetsDeleteBrokenHint
    is Local -> Strings.listBudgetsDeleteLocalOnlyHint
    is Remote,
    is Synced,
    is Detached,
    is Unknown -> Strings.listBudgetsDeleteLocalHint(serverName)
  }

@Composable
private fun DeleteOption(
  title: String,
  hint: String,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val border = if (isSelected) colors.accent else colors.cardShadow
  val background =
    if (isSelected) colors.accent.copy(alpha = SELECTED_ALPHA) else colors.cardBackground
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RounderCardShape)
        .background(background)
        .border(1.dp, border, RounderCardShape)
        .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
        .padding(Dimens.VeryLarge),
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    RadioButton(selected = isSelected, onClick = null, colors = colors.radioButton())
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = NameStyle, color = colors.pageText)
      Text(
        modifier = Modifier.padding(top = 2.dp),
        text = hint,
        style = typography.bodySmall,
        color = colors.pageTextLight,
      )
    }
  }
}

private const val SELECTED_ALPHA = 0.14f

@Preview
@Composable
private fun PreviewDeleteBudgetSheet(
  @PreviewParameter(DeleteBudgetSheetProvider::class) params: ColorParams<Budget>,
) =
  PreviewWithColorParams(params, isModal = true) {
    DeleteBudgetSheetContent(
      budget = this,
      serverName = "budget.example.com",
      isDeleting = false,
      onDelete = {},
      onCancel = {},
    )
  }

private class DeleteBudgetSheetProvider :
  ColorParamsProvider<Budget>(
    PreviewBudgetSynced,
    PreviewBudgetRemote,
    PreviewBudgetLocal,
    PreviewBudgetBroken,
  )
