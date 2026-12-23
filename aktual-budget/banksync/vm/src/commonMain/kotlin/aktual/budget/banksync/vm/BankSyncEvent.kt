package aktual.budget.banksync.vm

import aktual.budget.banksync.domain.BankSyncSummary
import kotlin.jvm.JvmInline

sealed interface BankSyncEvent {
  @JvmInline value class Finished(val summary: BankSyncSummary) : BankSyncEvent
}
