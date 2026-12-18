package aktual.budget.banksync.ui

import aktual.budget.banksync.domain.MappedField
import aktual.budget.banksync.domain.TransactionDirection
import aktual.budget.banksync.vm.settings.BankSyncToggle
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface BankSyncSettingsAction

internal value object NavigateBack : BankSyncSettingsAction

internal value object SaveSettings : BankSyncSettingsAction

internal value object RevertSettings : BankSyncSettingsAction

internal value object UnlinkAccount : BankSyncSettingsAction

internal value class SetToggle(val toggle: BankSyncToggle, val value: Boolean) :
  BankSyncSettingsAction

@JvmInline
internal value class SetDirection(val direction: TransactionDirection) : BankSyncSettingsAction

internal value class SetMapping(val field: MappedField, val value: String) : BankSyncSettingsAction
