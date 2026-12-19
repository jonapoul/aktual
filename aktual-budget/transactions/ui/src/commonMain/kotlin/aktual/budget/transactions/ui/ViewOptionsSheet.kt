package aktual.budget.transactions.ui

import aktual.budget.model.TransactionsDensity
import aktual.budget.transactions.vm.AccountOption
import aktual.budget.transactions.vm.AccountViewOptions
import aktual.core.l10n.Strings
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardColumn
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SectionLabel
import aktual.core.ui.SettingDivider
import aktual.core.ui.SettingRow
import aktual.core.ui.SheetPage
import aktual.core.ui.disabledIf
import aktual.core.ui.switch
import aktual.theme.hasAlternateRowColour
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.toImmutableList

private val Densities = TransactionsDensity.entries.toImmutableList()

// The global options apply to every list, the account's to its own list only
@Immutable
internal value class ViewOptions(
  val density: TransactionsDensity,
  val alternateRowColours: Boolean = false,
  val expandSplits: Boolean = false,
  val account: AccountViewOptions? = null,
)

@Composable
internal fun ViewOptionsSheet(
  options: ViewOptions,
  onAction: OnAction<Action>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualModalBottomSheet(
    modifier = modifier,
    onDismissRequest = onDismiss,
  ) {
    ViewOptionsContent(options = options, onAction = onAction)
  }
}

@Composable
private fun ViewOptionsContent(
  options: ViewOptions,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) =
  SheetPage(modifier = modifier, title = Strings.commonViewOptions) {
    AktualSlidingToggleButton(
      selected = options.density,
      options = Densities,
      onSelect = { onAction(Action.SetDensity(it)) },
      string = { it.string() },
      fontSize = textSizes.medium,
    )

    CardColumn(contentPadding = Zero) {
      // Only themes with their own alternate row colour shade rows, see hasAlternateRowColour
      SwitchRow(
        text = Strings.transactionsViewAlternateRows,
        subtitle =
          if (colors.hasAlternateRowColour) {
            null
          } else {
            Strings.transactionsViewAlternateRowsUnsupported
          },
        checked = options.alternateRowColours,
        onCheckedChange = { onAction(Action.SetAlternateRowColours(it)) },
        enabled = colors.hasAlternateRowColour,
      )
      SettingDivider()
      SwitchRow(
        text = Strings.transactionsViewExpandSplits,
        checked = options.expandSplits,
        onCheckedChange = { onAction(Action.SetExpandSplits(it)) },
      )
    }

    options.account?.let { AccountOptions(it, onAction) }
  }

@Composable
private fun AccountOptions(account: AccountViewOptions, onAction: OnAction<Action>) = Column {
  SectionLabel(Strings.transactionsViewThisAccount)

  CardColumn(contentPadding = Zero) {
    AccountSwitchRow(
      text = Strings.transactionsViewRunningBalance,
      checked = account.showRunningBalance,
      option = RunningBalance,
      onAction = onAction,
    )
    SettingDivider()
    AccountSwitchRow(
      text = Strings.transactionsViewHideReconciled,
      checked = account.hideReconciled,
      option = HideReconciledRows,
      onAction = onAction,
    )
    SettingDivider()
    AccountSwitchRow(
      text = Strings.transactionsViewExtraBalances,
      checked = account.showExtraBalances,
      option = ExtraBalances,
      onAction = onAction,
    )
  }
}

@Composable
private fun AccountSwitchRow(
  text: String,
  checked: Boolean,
  option: AccountOption,
  onAction: OnAction<Action>,
) =
  SwitchRow(
    text = text,
    checked = checked,
    onCheckedChange = { onAction(Action.SetAccountOption(option, it)) },
  )

// The whole row toggles the switch
@Composable
private fun SwitchRow(
  text: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  enabled: Boolean = true,
) =
  SettingRow(
    modifier =
      modifier.toggleable(
        value = checked,
        enabled = enabled,
        role = Role.Switch,
        onValueChange = onCheckedChange,
      ),
    onClick = null,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = text,
        style = typography.bodyLarge,
        color = colors.text.disabledIf(!enabled),
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = typography.bodySmall,
          color = colors.textTertiary.disabledIf(!enabled),
        )
      }
    }

    Switch(checked = checked, onCheckedChange = null, colors = colors.switch(), enabled = enabled)
  }

@Composable
private fun TransactionsDensity.string(): String =
  when (this) {
    Comfortable -> Strings.transactionsDensityComfortable
    Compact -> Strings.transactionsDensityCompact
    Dense -> Strings.transactionsDensityDense
  }

@Preview
@Composable
private fun PreviewViewOptions(
  @PreviewParameter(ViewOptionsProvider::class) params: ColorParams<ViewOptions>,
) =
  PreviewWithColorParams(params, isModal = true) {
    ViewOptionsContent(options = this, onAction = {})
  }

private class ViewOptionsProvider :
  ColorParamsProvider<ViewOptions>(
    "Comfortable" to ViewOptions(Comfortable),
    "Compact" to
      ViewOptions(
        density = Compact,
        alternateRowColours = true,
        account = AccountViewOptions(true, hideReconciled = false, showExtraBalances = true),
      ),
    "Dense" to ViewOptions(Dense, expandSplits = true),
  )
