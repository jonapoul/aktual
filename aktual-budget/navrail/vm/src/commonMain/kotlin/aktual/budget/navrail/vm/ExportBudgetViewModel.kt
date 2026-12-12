package aktual.budget.navrail.vm

import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.utils.BudgetExporter
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.utils.requireMessage
import aktual.core.utils.runSuspendCatching
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import java.io.OutputStream
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.BUFFERED
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.Path
import okio.buffer

@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class ExportBudgetViewModel
internal constructor(
  private val exporter: BudgetExporter,
  private val files: BudgetFiles,
  localPreferences: BudgetLocalPreferences,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  val isEncrypted: Boolean = localPreferences[EncryptKeyId] != null

  private val mutableState = MutableStateFlow<ExportBudgetState>(Idle)
  val state: StateFlow<ExportBudgetState> = mutableState.asStateFlow()

  private val readyChannel = Channel<ReadyBudgetExport>(BUFFERED)
  val exports: Flow<ReadyBudgetExport> = readyChannel.receiveAsFlow()

  private var exportJob: Job? = null

  fun export(target: ExportBudgetTarget) {
    if (mutableState.value is Exporting) return
    mutableState.update { Exporting }
    exportJob = viewModelScope.launch {
      // The zip is never encrypted, so delete it unless the UI takes it, and once the UI is done
      var unclaimedZip: Path? = null
      // A real finally, since reset() cancels the job and the zip still needs deleting
      try {
        runSuspendCatching {
          val export = exporter.export()
          unclaimedZip = export.path
          readyChannel.send(ready(export.fileName, export.path, target))
          unclaimedZip = null
          mutableState.update { Idle }
        }
          .onFailure { e ->
            log.e(TAG, e) { "Failed exporting budget" }
            mutableState.update { ExportBudgetState.Failed(e.requireMessage()) }
          }
      } finally {
        unclaimedZip?.let { files.fileSystem.delete(it, mustExist = false) }
      }
    }
  }

  private fun ready(fileName: String, path: Path, target: ExportBudgetTarget) =
    ReadyBudgetExport(
      fileName = fileName,
      target = target,
      write = { output ->
        files.fileSystem.source(path).buffer().inputStream().use { it.copyTo(output) }
      },
      onDone = { files.fileSystem.delete(path, mustExist = false) },
    )

  fun reset() {
    exportJob?.cancel()
    exportJob = null
    mutableState.update { Idle }
  }

  private companion object {
    const val TAG = "ExportBudgetViewModel"
  }
}

@Immutable
sealed interface ExportBudgetState {
  data object Idle : ExportBudgetState

  data object Exporting : ExportBudgetState

  @JvmInline value class Failed(val message: String) : ExportBudgetState
}

enum class ExportBudgetTarget {
  Share,
  Save,
}

/**
 * [write] copies the zip into a destination the platform picked. [onDone] deletes it, whether or
 * not it was written.
 */
@Immutable
data class ReadyBudgetExport(
  val fileName: String,
  val target: ExportBudgetTarget,
  val write: (OutputStream) -> Unit,
  val onDone: () -> Unit,
)
