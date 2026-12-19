package aktual.budget.sync.components

import aktual.budget.sync.vm.KeyPasswordState
import aktual.budget.sync.vm.KeyPasswordState.Active
import aktual.budget.sync.vm.KeyPasswordState.Inactive
import aktual.budget.sync.vm.SyncOverallState
import aktual.budget.sync.vm.SyncStep
import aktual.budget.sync.vm.SyncStep.DownloadingDatabase
import aktual.budget.sync.vm.SyncStep.FetchingFileInfo
import aktual.budget.sync.vm.SyncStep.ValidatingDatabase
import aktual.budget.sync.vm.SyncStepState
import aktual.budget.sync.vm.SyncStepState.DefiniteProgress
import aktual.budget.sync.vm.SyncStepState.Failed
import aktual.budget.sync.vm.SyncStepState.IndefiniteProgress
import aktual.budget.sync.vm.SyncStepState.NeedsPassword
import aktual.budget.sync.vm.SyncStepState.NotStarted
import aktual.budget.sync.vm.SyncStepState.Succeeded
import aktual.core.model.MB
import aktual.core.model.Password
import aktual.core.ui.ColorParamsProvider
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf

internal value class SyncBudgetSheetParams(
  val overallState: SyncOverallState,
  val passwordState: KeyPasswordState,
  val stepStates: ImmutableMap<SyncStep, SyncStepState>,
)

internal class SyncBudgetSheetProvider :
  ColorParamsProvider<SyncBudgetSheetParams>(
    "Fetching" to
      SyncBudgetSheetParams(
        overallState = InProgress,
        passwordState = Inactive,
        stepStates =
          persistentMapOf(
            FetchingFileInfo to IndefiniteProgress,
            DownloadingDatabase to DefiniteProgress(read = 0.3.MB, total = 4.2.MB),
            ValidatingDatabase to NotStarted,
          ),
      ),
    "Downloading" to
      SyncBudgetSheetParams(
        overallState = InProgress,
        passwordState = Inactive,
        stepStates =
          persistentMapOf(
            FetchingFileInfo to Succeeded,
            DownloadingDatabase to DefiniteProgress(read = 1.9.MB, total = 4.2.MB),
            ValidatingDatabase to NotStarted,
          ),
      ),
    "Opening" to
      SyncBudgetSheetParams(
        overallState = InProgress,
        passwordState = Inactive,
        stepStates =
          persistentMapOf(
            FetchingFileInfo to Succeeded,
            DownloadingDatabase to Succeeded,
            ValidatingDatabase to IndefiniteProgress,
          ),
      ),
    "Failed" to
      SyncBudgetSheetParams(
        overallState = SyncOverallState.Failed,
        passwordState = Inactive,
        stepStates =
          persistentMapOf(
            FetchingFileInfo to Succeeded,
            DownloadingDatabase to Failed("Server responded with HTTP 502 (Bad Gateway)"),
            ValidatingDatabase to NotStarted,
          ),
      ),
    "Needs password" to
      SyncBudgetSheetParams(
        overallState = SyncOverallState.NeedsPassword,
        passwordState = Active(input = Empty),
        stepStates =
          persistentMapOf(
            FetchingFileInfo to Succeeded,
            DownloadingDatabase to Succeeded,
            ValidatingDatabase to NeedsPassword,
          ),
      ),
    "Wrong password" to
      SyncBudgetSheetParams(
        overallState = SyncOverallState.NeedsPassword,
        passwordState = Active(input = Password("hunter2"), isWrong = true),
        stepStates =
          persistentMapOf(
            FetchingFileInfo to Succeeded,
            DownloadingDatabase to Succeeded,
            ValidatingDatabase to NeedsPassword,
          ),
      ),
  )
