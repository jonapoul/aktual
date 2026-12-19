package aktual.budget.banksync.vm.settings

sealed interface BankSyncSettingsEvent {
  value object Saved : BankSyncSettingsEvent

  @JvmInline value class SaveFailed(val cause: String?) : BankSyncSettingsEvent

  value object Unlinked : BankSyncSettingsEvent

  @JvmInline value class UnlinkFailed(val cause: String?) : BankSyncSettingsEvent
}
