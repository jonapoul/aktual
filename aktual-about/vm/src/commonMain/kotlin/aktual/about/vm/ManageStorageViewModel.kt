package aktual.about.vm

import aktual.about.vm.ManageStorageState.Loaded
import aktual.about.vm.StorageNavEvent.ActiveBudgetCleared
import aktual.apilog.ApiCallRepository
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.utils.BudgetFiles
import aktual.core.model.Bytes
import aktual.core.model.Percent
import aktual.core.model.bytes
import aktual.core.utils.AppDirectory
import aktual.core.utils.CoroutineContexts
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
  private val apiCalls: ApiCallRepository,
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

  fun reload() {
    loadStorageInfo()
  }

  fun showSheet(sheet: StorageSheet) {
    mutableState.update { current ->
      if (current is Loaded) current.copy(sheet = sheet) else current
    }
  }

  fun dismissSheet() {
    mutableState.update { current ->
      if (current is Loaded) {
        current.copy(sheet = None)
      } else {
        current
      }
    }
  }

  fun clearAllFiles() {
    viewModelScope.launch {
      dismissSheet()
      runLevelController.onServerCleared()
      // The API log stays open, so empty it rather than pulling the file out from under it
      apiCalls.clear()
      withContext(contexts.io) {
        val root = appDirectory.get()
        with(files.fileSystem) {
          list(root).filterNot { apiCalls.ownsFile(it.name) }.forEach { deleteRecursively(it) }
        }
      }
      log.d(TAG) { "Cleared all files" }
      navEventChannel.send(AllFilesCleared)
      loadStorageInfo()
    }
  }

  fun clearBudget(id: BudgetId) {
    viewModelScope.launch {
      dismissSheet()
      val wasActiveBudget = runLevelState[BudgetGraph::class]?.id == id
      if (wasActiveBudget) {
        runLevelController.onBudgetClosed()
      }
      withContext(contexts.io) {
        // The same budget can be downloaded from more than one server, so clear every copy
        files
          .listAllDirectories()
          .filter { it.name == id.value }
          .forEach { dir ->
            files.fileSystem.deleteRecursively(dir)
          }
      }
      log.d(TAG) { "Cleared budget $id" }
      if (wasActiveBudget) {
        navEventChannel.send(ActiveBudgetCleared(id))
      }
      loadStorageInfo()
    }
  }

  fun clearCache() {
    viewModelScope.launch {
      dismissSheet()
      withContext(contexts.io) {
        val tmp = files.tmp()
        if (files.fileSystem.exists(tmp)) {
          files.fileSystem.deleteRecursively(tmp)
          files.fileSystem.createDirectories(tmp)
        }
      }
      customThemeCache.clear()
      log.d(TAG) { "Cleared cache" }
      loadStorageInfo()
    }
  }

  fun clearLogs() {
    viewModelScope.launch {
      dismissSheet()
      withContext(contexts.io) {
        val dir = logStorage.directory()
        with(files.fileSystem) {
          if (exists(dir)) list(dir).filter { LogFileFormat.isLogFile(it.name) }.forEach(::delete)
        }
      }
      log.d(TAG) { "Cleared logs" }
      loadStorageInfo()
    }
  }

  fun clearApiLog() {
    viewModelScope.launch {
      dismissSheet()
      apiCalls.clear()
      log.d(TAG) { "Cleared API calls" }
      loadStorageInfo()
    }
  }

  fun clearPreferences() {
    viewModelScope.launch {
      dismissSheet()
      dataStore.edit { it.clear() }
      log.d(TAG) { "Cleared preferences" }
      navEventChannel.send(PreferencesCleared)
      loadStorageInfo()
    }
  }

  private fun loadStorageInfo() {
    viewModelScope.launch {
      val loaded = withContext(contexts.io) { computeStorageInfo() }
      mutableState.update { current ->
        val sheet = (current as? Loaded)?.sheet ?: None
        loaded.copy(sheet = sheet)
      }
    }
  }

  private suspend fun computeStorageInfo(): Loaded {
    val root = appDirectory.get()
    val themesDir = root / "themes"
    val tmpDir = files.tmp()

    val budgetItems =
      files
        .listAllDirectories()
        .groupBy { it.name }
        .map { [name, dirs] ->
          val budgetName =
            try {
              dirs.firstNotNullOfOrNull { files.readMetadataAt(it)?.get(BudgetName) } ?: name
            } catch (_: Exception) {
              name
            }
          val size = dirs.sumOf { directorySize(it).numBytes }.bytes
          BudgetStorageItem(id = BudgetId(name), name = budgetName, size = size)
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
    val apiLogSize = apiCalls.storageSize().bytes
    val rootSize = directorySize(root)
    val totalSize = if (logsOutsideRoot) (rootSize.numBytes + logsSize.numBytes).bytes else rootSize
    val otherSize =
      (totalSize.numBytes -
          budgetsTotal.numBytes -
          cacheSize.numBytes -
          logsSize.numBytes -
          apiLogSize.numBytes -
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
      apiLogSize = apiLogSize,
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

  private companion object {
    const val TAG = "ManageStorageViewModel"
  }
}

private fun Path.startsWith(other: Path): Boolean =
  this == other || generateSequence(parent) { it.parent }.any { it == other }
