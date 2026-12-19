package aktual.budget.list.vm

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ImportBudgetState {
  value object Idle : ImportBudgetState

  value object Importing : ImportBudgetState

  @JvmInline value class Failed(val reason: ImportFailure) : ImportBudgetState
}

enum class ImportFailure {
  NotZip,
  MissingFiles,
  BadMetadata,
  Unknown,
}
