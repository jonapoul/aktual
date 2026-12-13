package aktual.budget.list.ui

import aktual.budget.list.vm.BudgetOwner
import aktual.budget.list.vm.needsKey
import aktual.budget.model.Budget
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.CloudCheck
import aktual.core.icons.CloudDownload
import aktual.core.icons.CloudUnknown
import aktual.core.icons.CloudWarning
import aktual.core.icons.FileDouble
import aktual.core.icons.Key
import aktual.core.icons.LockClosed
import aktual.core.icons.Refresh
import aktual.core.icons.material.Build
import aktual.core.icons.material.MaterialIcons
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardShape
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
internal fun BudgetStatusIcon(budget: Budget, modifier: Modifier = Modifier) {
  val tint = budget.tint(colors)
  Box(
    modifier = modifier.size(StatusIconSize).background(tint.copy(alpha = TINT_ALPHA), CircleShape),
    contentAlignment = Center,
  ) {
    Icon(
      modifier = Modifier.size(20.dp),
      imageVector = budget.icon(),
      contentDescription = null,
      tint = tint,
    )
  }
}

/** One line under the name: the state, then whether it's encrypted, then its owner. */
@Composable
internal fun BudgetMeta(budget: Budget, owner: BudgetOwner?, modifier: Modifier = Modifier) {
  FlowRow(
    modifier = modifier.padding(top = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
    itemVerticalAlignment = CenterVertically,
  ) {
    when {
      budget is Detached -> {
        Badge(Strings.listBudgetsOutOfSync, colors.warningBackground, colors.warningText)
        MetaText(Strings.listBudgetsResetOnServer)
      }
      budget is Broken -> {
        Badge(Strings.listBudgetsCantOpen, colors.errorBackground, colors.errorText)
        MetaText(Strings.listBudgetsMissingOnServer)
      }
      budget.needsKey -> {
        Badge(Strings.listBudgetsNeedsPassword, colors.warningBackground, colors.warningText)
        MetaText(Strings.listBudgetsEncrypted)
      }
      else -> {
        MetaText(budget.statusText())
        if (budget.encryptKeyId != null) Encrypted()
      }
    }

    if (owner != null) MetaText(Strings.listBudgetsOwner(ownerName(owner)))
  }
}

/** Fixes a problem straight from the row. Sits before the chevron. */
@Composable
internal fun BudgetInlineAction(
  budget: Budget,
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) {
  when {
    budget is Detached ->
      AktualIconButton(
        modifier = modifier,
        imageVector = AktualIcons.Refresh,
        contentDescription = Strings.listBudgetsRedownload(budget.name),
        onClick = { onAction(Redownload(budget)) },
      )

    // The server no longer has it, so removing the copy here is the only fix
    budget is Broken ->
      AktualIconButton(
        modifier = modifier,
        imageVector = MaterialIcons.Build,
        contentDescription = Strings.listBudgetsFix(budget.name),
        onClick = { onAction(Delete(budget)) },
      )

    // Opening it goes through the download sheet, which asks for the password
    budget.needsKey ->
      AktualIconButton(
        modifier = modifier,
        imageVector = AktualIcons.Key,
        contentDescription = Strings.listBudgetsEnterPassword(budget.name),
        onClick = { onAction(Open(budget)) },
      )
  }
}

@Composable
private fun MetaText(text: String) =
  Text(text = text, style = typography.bodySmall, color = colors.pageTextLight)

@Composable
private fun Encrypted() =
  Row(
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    Icon(
      modifier = Modifier.size(12.dp),
      imageVector = AktualIcons.LockClosed,
      contentDescription = null,
      tint = colors.pageTextLight,
    )
    MetaText(Strings.listBudgetsEncrypted)
  }

@Composable
private fun Badge(text: String, background: Color, foreground: Color) =
  Text(
    modifier =
      Modifier.background(background, CardShape).padding(horizontal = 6.dp, vertical = 1.dp),
    text = text,
    style = typography.labelMedium,
    color = foreground,
  )

@Composable
private fun Budget.statusText(): String =
  when (this) {
    is Local -> Strings.listBudgetsStatusLocal
    is Remote -> Strings.listBudgetsStatusRemote
    is Synced -> Strings.commonSynced
    is Unknown -> Strings.listBudgetsStatusUnknown
    is Detached -> Strings.listBudgetsOutOfSync
    is Broken -> Strings.listBudgetsCantOpen
  }

@Composable
private fun ownerName(owner: BudgetOwner) =
  when (owner) {
    is Named -> owner.name
    Server -> Strings.listBudgetsOwnerServer
    Unassigned -> Strings.listBudgetsOwnerUnassigned
  }

@Stable
private fun Budget.icon(): ImageVector =
  when {
    this is Broken -> AktualIcons.AlertTriangle
    this is Detached -> AktualIcons.CloudWarning
    needsKey -> AktualIcons.LockClosed
    this is Local -> AktualIcons.FileDouble
    this is Remote -> AktualIcons.CloudDownload
    this is Synced -> AktualIcons.CloudCheck
    else -> AktualIcons.CloudUnknown
  }

@Stable
private fun Budget.tint(colors: Colors): Color =
  when {
    this is Broken -> colors.errorText
    this is Detached || needsKey -> colors.warningText
    this is Synced -> colors.numberPositive
    this is Local -> colors.pageTextPositive
    else -> colors.pageTextLight
  }

internal val StatusIconSize = 36.dp
private const val TINT_ALPHA = 0.14f
