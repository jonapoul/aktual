package aktual.budget.sync.vm

import aktual.api.model.sync.EncryptMeta
import aktual.api.model.sync.UserFile
import aktual.budget.encryption.DecryptResult
import aktual.budget.model.BudgetId
import aktual.budget.sync.vm.SyncStep.DownloadingDatabase
import aktual.budget.sync.vm.SyncStep.FetchingFileInfo
import aktual.budget.sync.vm.SyncStep.ValidatingDatabase
import aktual.budget.utils.BudgetFiles
import aktual.core.model.Password
import aktual.core.utils.launchInfiniteLoop
import aktual.di.LoggedInScope
import aktual.di.RunLevelController
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.Path

@Stable
@AssistedInject
class SyncBudgetViewModel
internal constructor(
  @Assisted private val budgetId: BudgetId,
  private val fileDownloader: BudgetFileDownloader,
  private val infoFetcher: BudgetInfoFetcher,
  private val decrypter: BudgetDecrypter,
  private val importer: DownloadedBudgetImporter,
  private val files: BudgetFiles,
  private val runLevelController: RunLevelController,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private var cachedData: CachedEncryptedData? = null

  private val mutablePasswordState = MutableStateFlow<KeyPasswordState>(Inactive)
  val passwordState: StateFlow<KeyPasswordState> = mutablePasswordState.asStateFlow()

  private val mutableSteps =
    MutableStateFlow<PersistentMap<SyncStep, SyncStepState>>(defaultStates())
  val stepStates: StateFlow<ImmutableMap<SyncStep, SyncStepState>> = mutableSteps.asStateFlow()

  val overallState: StateFlow<SyncOverallState> =
    viewModelScope.launchMolecule(Immediate) {
      val stepStates by mutableSteps.collectAsState()
      val states = stepStates.values
      when {
        states.all { it == NotStarted } -> NotStarted
        states.all { it == Succeeded } -> Succeeded
        states.any { it is InProgress } -> InProgress
        states.any { it is Failed } -> Failed
        states.any { it == NeedsPassword } -> NeedsPassword
        else -> InProgress
      }
    }

  private var syncJob: Job? = null
  private var logStatesJob: Job? = null

  init {
    log.d { "init" }
    start()
  }

  override fun onCleared() {
    syncJob?.cancel()
    logStatesJob?.cancel()

    with(files) {
      fileSystem.delete(encryptedZip(budgetId))
      fileSystem.delete(decryptedZip(budgetId))
    }
  }

  fun clearBudget() {
    log.v { "clearBudget" }
    runLevelController.onBudgetClosed()
  }

  fun enterKeyPassword(input: Password) = mutablePasswordState.update {
    KeyPasswordState.Active(input)
  }

  fun dismissKeyPasswordDialog() = mutablePasswordState.update { Inactive }

  fun confirmKeyPassword() {
    log.v { "confirmKeyPassword" }
    val state = mutablePasswordState.value
    if (state !is Active || state.input.value.isEmpty()) return
    dismissKeyPasswordDialog()
    val cachedData = cachedData
    val meta = cachedData?.meta
    val keyId = meta?.keyId

    @Suppress("ComplexCondition")
    if (cachedData == null || meta == null || keyId == null) {
      error("Should never happen? state=$state, cachedData=$cachedData, meta=$meta, keyId=$keyId")
    }

    setStepState(ValidatingDatabase, IndefiniteProgress)
    viewModelScope.launch {
      val path = cachedData.encryptedPath
      val result = decrypter.decrypt(budgetId, state.input, meta, keyId, path)
      if (result == null) {
        setStepState(ValidatingDatabase, NeedsPassword)
        mutablePasswordState.update { KeyPasswordState.Active(state.input, isWrong = true) }
      } else {
        handleDecryptResult(result, path, meta, cachedData.userFile)
      }
    }
  }

  fun start() {
    log.d { "start" }
    syncJob?.cancel()
    logStatesJob?.cancel()
    mutableSteps.update { defaultStates() }
    dismissKeyPasswordDialog()

    logStatesJob = viewModelScope.launchInfiniteLoop {
      logStates()
      delay(duration = 0.1.seconds)
    }

    syncJob = viewModelScope.launch {
      val userFileDeferred = async { fetchUserFileInfo() }
      val fileDownloadDeferred = async { downloadBudgetFileAsync() }
      val userFile = userFileDeferred.await()
      val downloadedPath = fileDownloadDeferred.await()

      logStatesJob?.cancel()
      logStates()

      if (userFile == null || downloadedPath == null) {
        log.w(TAG) { "Failed syncing?" }
        return@launch
      }

      setStepState(ValidatingDatabase, IndefiniteProgress)

      log.i(TAG) { "Succeeded syncing: $userFile and $downloadedPath" }
      val decryptResult = decrypter.decrypt(budgetId, userFile, downloadedPath)
      handleDecryptResult(decryptResult, downloadedPath, userFile.encryptMeta, userFile)
    }
  }

  private fun logStates() {
    val stateMap = mutableSteps.value
    log.v { "stepState=$stateMap" }
  }

  private suspend fun fetchUserFileInfo(): UserFile? {
    setStepState(FetchingFileInfo, IndefiniteProgress)
    return when (val result = infoFetcher.fetch(budgetId)) {
      is Failure -> {
        setStepState(FetchingFileInfo, SyncStepState.Failed(result.reason))
        null
      }

      is Success -> {
        setStepState(FetchingFileInfo, Succeeded)
        result.userFile
      }
    }
  }

  private suspend fun downloadBudgetFileAsync(): Path? {
    var downloadedDbPath: Path? = null
    setStepState(DownloadingDatabase, IndefiniteProgress)

    fileDownloader.download(budgetId).collect { state ->
      val stepState =
        when (state) {
          is InProgress -> SyncStepState.DefiniteProgress(state.read, state.total)

          is Failure -> SyncStepState.Failed(state.message)

          is Done -> {
            downloadedDbPath = state.path
            Succeeded
          }
        }
      setStepState(DownloadingDatabase, stepState)
    }
    return downloadedDbPath
  }

  @Suppress("ExplicitCollectionElementAccessMethod")
  private fun setStepState(step: SyncStep, state: SyncStepState) {
    mutableSteps.update { stepStates -> stepStates.putting(step, state) }
  }

  private suspend fun handleDecryptResult(
    result: DecryptResult,
    encryptedPath: Path,
    meta: EncryptMeta?,
    userFile: UserFile,
  ) {
    log.i { "decryptResult=$result" }
    when (result) {
      is Failure -> handleDecryptFailure(result, encryptedPath, userFile, meta)
      is DecryptedFile -> importDatabase(result.path, userFile)
      is NotNeeded -> importDatabase(result.path, userFile)
      is DecryptedBuffer -> error("Should never happen!")
    }
  }

  private fun handleDecryptFailure(
    result: DecryptResult.Failure,
    encryptedPath: Path,
    userFile: UserFile,
    meta: EncryptMeta?,
  ) {
    val message =
      when (result) {
        is FailedFetchingKey -> "Fetching key"

        is UnknownAlgorithm -> "Unknown algorithm: ${result.algorithm}"

        is OtherFailure -> "Other failure: ${result.message}"

        MissingKey -> {
          cachedData = CachedEncryptedData(encryptedPath, userFile, meta)
          setStepState(ValidatingDatabase, NeedsPassword)
          mutablePasswordState.update { KeyPasswordState.Active(Empty) }
          return
        }
      }
    setStepState(ValidatingDatabase, SyncStepState.Failed(message))
  }

  private suspend fun importDatabase(path: Path, userFile: UserFile) {
    when (val result = importer.import(budgetId, path, userFile)) {
      is Failure -> setStepState(ValidatingDatabase, SyncStepState.Failed(result.toString()))
      is Success -> setStepState(ValidatingDatabase, Succeeded)
    }
  }

  private value class CachedEncryptedData(
    val encryptedPath: Path,
    val userFile: UserFile,
    val meta: EncryptMeta?,
  )

  private companion object {
    const val TAG = "SyncBudgetViewModel"

    fun defaultStates() =
      persistentMapOf(
        FetchingFileInfo to SyncStepState.NotStarted,
        DownloadingDatabase to SyncStepState.NotStarted,
        ValidatingDatabase to SyncStepState.NotStarted,
      )
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(LoggedInScope::class)
  interface Factory : ManualViewModelAssistedFactory {
    fun create(budgetId: BudgetId): SyncBudgetViewModel
  }
}
