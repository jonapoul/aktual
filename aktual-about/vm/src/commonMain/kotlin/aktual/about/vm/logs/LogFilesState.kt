package aktual.about.vm.logs

import aktual.about.model.LogFile
import aktual.core.model.Bytes
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate

@Immutable
sealed interface LogFilesState {
  value object Loading : LogFilesState

  value object Empty : LogFilesState

  value class Loaded(
    val files: ImmutableList<LogFile>,
    val totalSize: Bytes,
    val today: LocalDate,
  ) : LogFilesState
}
