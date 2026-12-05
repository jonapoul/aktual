package aktual.about.vm

import aktual.about.vm.ManageStorageState.Loaded
import aktual.about.vm.StorageNavEvent.ActiveBudgetCleared
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.utils.BudgetFiles
import aktual.core.model.Bytes
import aktual.core.model.Percent
import aktual.core.model.bytes
import aktual.core.model.unaryPlus
import aktual.core.utils.AppDirectory
import aktual.core.utils.preferencesFile
import aktual.di.AppScope
import aktual.di.BudgetGraph
import aktual.di.RunLevelController
import aktual.di.RunLevelState
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.logging.LogFileFormat
import aktual.logging.LogStorage
import aktual.theme.CustomThemeCache
import alakazam.kotlin.CoroutineContexts
import androidx.compose.runtime.Stable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import java.io.File
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.BUFFERED
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path

@Stable
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ManageStorageViewModel
internal constructor(
  private val files: BudgetFiles,
  private val appDirectory: AppDirectory,
  private val logStorage: LogStorage,
  private val contexts: CoroutineContexts,
  private val customThemeCache: CustomThemeCache,
  private val runLevelState: RunLevelState,
  private val runLevelController: RunLevelController,
  private val dataStore: DataStore<Preferences>,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {

  private val mutableState = MutableStateFlow<ManageStorageState>(Loading)
  val state: StateFlow<ManageStorageState> = mutableState.asStateFlow()

  private val navEventChannel = Channel<StorageNavEvent>(BUFFERED)
  val navigationEvents: Flow<StorageNavEvent> = navEventChannel.receiveAsFlow()

  init {
    loadStorageInfo()
  }

  fun reload() {
    loadStorageInfo()
  }

  fun showDialog(dialog: StorageDialog) {
    mutableState.update { current ->
      if (current is Loaded) current.copy(dialog = dialog) else current
    }
  }

  fun dismissDialog() {
    mutableState.update { current ->
      if (current is Loaded) {
        current.copy(dialog = None)
      } else {
        current
      }
    }
  }

  fun clearAllFiles() {
    viewModelScope.launch {
      dismissDialog()
      runLevelController.onServerCleared()
      withContext(contexts.io) {
        val root = appDirectory.get()
        with(files.fileSystem) { list(root).forEach { deleteRecursively(it) } }
      }
      log.d { "Cleared all files" }
      navEventChannel.send(AllFilesCleared)
      loadStorageInfo()
    }
  }

  fun clearBudget(id: BudgetId) {
    viewModelScope.launch {
      dismissDialog()
      val wasActiveBudget = runLevelState[BudgetGraph::class]?.id == id
      if (wasActiveBudget) {
        runLevelController.onBudgetClosed()
      }
      withContext(contexts.io) {
        val budgetDir = files.directory(id)
        if (files.fileSystem.exists(budgetDir)) {
          files.fileSystem.deleteRecursively(budgetDir)
        }
      }
      log.d { "Cleared budget $id" }
      if (wasActiveBudget) {
        navEventChannel.send(ActiveBudgetCleared(id))
      }
      loadStorageInfo()
    }
  }

  fun clearCache() {
    viewModelScope.launch {
      dismissDialog()
      withContext(contexts.io) {
        val tmp = files.tmp()
        if (files.fileSystem.exists(tmp)) {
          files.fileSystem.deleteRecursively(tmp)
          files.fileSystem.createDirectories(tmp)
        }
      }
      customThemeCache.clear()
      log.d { "Cleared cache" }
      loadStorageInfo()
    }
  }

  fun clearLogs() {
    viewModelScope.launch {
      dismissDialog()
      withContext(contexts.io) {
        val dir = logStorage.directory()
        with(files.fileSystem) {
          if (exists(dir)) list(dir).filter { LogFileFormat.isLogFile(it.name) }.forEach(::delete)
        }
      }
      log.d { "Cleared logs" }
      loadStorageInfo()
    }
  }

  fun clearPreferences() {
    viewModelScope.launch {
      dismissDialog()
      dataStore.edit { it.clear() }
      log.d { "Cleared preferences" }
      navEventChannel.send(PreferencesCleared)
      loadStorageInfo()
    }
  }

  private fun loadStorageInfo() {
    viewModelScope.launch {
      val loaded = withContext(contexts.io) { computeStorageInfo() }
      mutableState.update { current ->
        val dialog = (current as? Loaded)?.dialog ?: None
        loaded.copy(dialog = dialog)
      }
    }
  }

  private fun computeStorageInfo(): Loaded {
    val root = appDirectory.get()
    val budgetsDir = files.directoryPath
    val themesDir = root / "themes"
    val tmpDir = files.tmp()

    val budgetItems = buildList {
      if (files.fileSystem.exists(budgetsDir)) {
        for (entry in files.fileSystem.list(budgetsDir)) {
          val metadata = files.fileSystem.metadataOrNull(entry)
          if (entry == tmpDir || metadata?.isDirectory != true) continue

          val budgetId = BudgetId(entry.name)
          val name =
            try {
              files.readMetadata(budgetId)?.get(BudgetName) ?: entry.name
            } catch (_: Exception) {
              entry.name
            }
          val size = directorySize(entry)
          +BudgetStorageItem(id = budgetId, name = name, size = size)
        }
      }
    }
      .sortedByDescending { it.size }
      .toImmutableList()

    val budgetsTotal = budgetItems.sumOf { it.size.numBytes }.bytes
    val cacheSize = (directorySize(tmpDir).numBytes + directorySize(themesDir).numBytes).bytes
    val logsDir = logStorage.directory().normalized()
    val logsSize = directorySize(logsDir)
    // On Windows the logs sit in APPDATA, outside the app directory
    val logsOutsideRoot = !logsDir.startsWith(root.normalized())
    val preferencesSize = fileSize(appDirectory.preferencesFile())
    val rootSize = directorySize(root)
    val totalSize = if (logsOutsideRoot) (rootSize.numBytes + logsSize.numBytes).bytes else rootSize
    val otherSize =
      (totalSize.numBytes -
          budgetsTotal.numBytes -
          cacheSize.numBytes -
          logsSize.numBytes -
          preferencesSize.numBytes)
        .coerceAtLeast(0L)
        .bytes
    val deviceTotalStorage = File(root.toString()).totalSpace.bytes

    return Loaded(
      totalSize = totalSize,
      percentTotalStorage =
        Percent(numerator = totalSize.numBytes, denominator = deviceTotalStorage.numBytes),
      budgets = budgetItems,
      cacheSize = cacheSize,
      logsSize = logsSize,
      preferencesSize = preferencesSize,
      otherSize = otherSize,
    )
  }

  private fun fileSize(path: Path): Bytes =
    (files.fileSystem.metadataOrNull(path)?.size ?: 0L).bytes

  private fun directorySize(path: Path): Bytes {
    if (!files.fileSystem.exists(path)) return Zero
    return files.fileSystem
      .listRecursively(path)
      .sumOf { files.fileSystem.metadataOrNull(it)?.size ?: 0L }
      .bytes
  }
}

private fun Path.startsWith(other: Path): Boolean =
  this == other || generateSequence(parent) { it.parent }.any { it == other }
