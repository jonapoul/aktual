package aktual.users.vm

import aktual.api.client.UserAccessApi
import aktual.api.model.admin.AccessUser
import aktual.api.model.admin.AdminResponse
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.utils.requireMessage
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.users.domain.CurrentUserHolder
import aktual.users.domain.OwnershipChanges
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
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

/**
 * Who can open the current budget, for its owner or an admin to give or take away access.
 *
 * See packages/desktop-client/src/components/admin/UserAccess/UserAccess.tsx
 */
@Stable
@ViewModelKey
@ContributesIntoMap(BudgetScope::class)
class UserAccessViewModel
internal constructor(
  private val api: UserAccessApi,
  private val localPreferences: BudgetLocalPreferences,
  private val currentUser: CurrentUserHolder,
  private val ownershipChanges: OwnershipChanges,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableState = MutableStateFlow<UserAccessState>(AccessLoading)
  private val mutableSheet = MutableStateFlow<UserAccessSheet?>(null)
  private val lostAccessChannel = Channel<Unit>(BUFFERED)
  private var loadJob: Job? = null

  val state: StateFlow<UserAccessState> = mutableState.asStateFlow()
  val sheet: StateFlow<UserAccessSheet?> = mutableSheet.asStateFlow()

  // Emits when the user can no longer open the budget, after giving it away
  val lostAccess: Flow<Unit> = lostAccessChannel.receiveAsFlow()

  init {
    reload()
  }

  fun reload() = load(showLoading = true)

  // Without the loading state, so a change doesn't flash shimmers over the list
  private fun refresh() = load(showLoading = false)

  private fun load(showLoading: Boolean) {
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      if (showLoading) mutableState.update { AccessLoading }
      val state = fetch()
      mutableState.update { state }
    }
  }

  fun grant() {
    val state = mutableState.value as? AccessLoaded ?: return
    mutableSheet.update { GrantAccess(state.available) }
  }

  fun confirmGrant(user: AccessItem) {
    val sheet = mutableSheet.value as? GrantAccess ?: return
    if (sheet.busyId != null) return
    val budget = localPreferences[CloudFileId] ?: return
    mutableSheet.update { sheet.copy(busyId = user.id, failure = null) }

    viewModelScope.launch {
      val response = request("granting access") { api.grant(budget, user.id) }
      // Already having access means someone else got there first, which is what was wanted
      if (response is Success || response is Failed && response.reason == UserAlreadyHasAccess) {
        mutableSheet.update { null }
        refresh()
      } else {
        showFailure(
          sheet.copy(busyId = null, failure = ChangeFailure((response as? Failed)?.reason)),
        )
      }
    }
  }

  fun revoke(user: AccessItem) {
    mutableSheet.update { RevokeAccess(user) }
  }

  fun confirmRevoke() {
    val sheet = mutableSheet.value as? RevokeAccess ?: return
    if (sheet.isBusy) return
    val budget = localPreferences[CloudFileId] ?: return
    mutableSheet.update { sheet.copy(isBusy = true, failure = null) }

    viewModelScope.launch {
      val response = request("revoking access") { api.revoke(budget, listOf(sheet.user.id)) }
      if (response is Success) {
        mutableSheet.update { null }
        // Drop them straight away so the row animates out, then catch up with the server
        mutableState.update { state -> state.without(sheet.user) }
        refresh()
      } else {
        showFailure(
          sheet.copy(isBusy = false, failure = ChangeFailure((response as? Failed)?.reason)),
        )
      }
    }
  }

  fun transfer() {
    val state = mutableState.value as? AccessLoaded ?: return
    val candidates =
      (state.users + state.available).filterNot { it.isOwner }.sortedWith(ORDER).toImmutableList()
    val losesAccess = currentUser.value?.isAdmin != true
    mutableSheet.update { TransferOwnership(candidates, losesAccess) }
  }

  fun selectOwner(user: AccessItem) {
    mutableSheet.update { sheet ->
      if (sheet is TransferOwnership && !sheet.isBusy) sheet.copy(selectedId = user.id) else sheet
    }
  }

  fun confirmTransfer() {
    val sheet = mutableSheet.value as? TransferOwnership ?: return
    val newOwner = sheet.selectedId ?: return
    if (sheet.isBusy) return
    val budget = localPreferences[CloudFileId] ?: return
    mutableSheet.update { sheet.copy(isBusy = true, failure = null) }

    viewModelScope.launch {
      val response = request("transferring ownership") { api.transferOwnership(budget, newOwner) }
      if (response is Success) {
        mutableSheet.update { null }
        ownershipChanges.onTransferred()
        if (sheet.losesAccess) lostAccessChannel.send(Unit) else refresh()
      } else {
        showFailure(
          sheet.copy(isBusy = false, failure = ChangeFailure((response as? Failed)?.reason)),
        )
      }
    }
  }

  fun dismissSheet() {
    mutableSheet.update { null }
  }

  // Leaves the sheet closed if it was dismissed while the request ran
  private fun showFailure(sheet: UserAccessSheet) {
    mutableSheet.update { current -> current?.let { sheet } }
  }

  private suspend fun <T> request(
    action: String,
    block: suspend () -> AdminResponse<T>,
  ): AdminResponse<T>? =
    runCatchingCancellable(
      attempt = { block() },
      onFailure = { e ->
        log.e(e) { "Failed $action" }
        null
      },
    )

  private suspend fun fetch(): UserAccessState {
    val budget = localPreferences[CloudFileId] ?: return AccessNotSynced
    return runCatchingCancellable(
      attempt = { fetch(budget) },
      onFailure = { e ->
        log.e(e) { "Failed loading user access" }
        AccessFailure(e.requireMessage())
      },
    )
  }

  // The user list covers the owner too, who has no access row of their own
  private suspend fun fetch(budget: BudgetId): UserAccessState =
    when (val response = api.users(budget)) {
      is Success -> {
        val (users, available) = response.data.partition { it.isOwner || it.hasAccess }
        AccessLoaded(users.toItems(), available.toItems())
      }

      is Failed -> AccessFailure(response.reason?.reason)
      AdminResponse.Unsupported -> AccessUnsupported
    }

  private fun List<AccessUser>.toItems(): ImmutableList<AccessItem> = map {
    it.toItem()
  }
    .sortedWith(ORDER)
    .toImmutableList()

  private fun AccessUser.toItem() =
    AccessItem(
      id = userId,
      userName = userName,
      displayName = displayName?.takeIf { it.isNotBlank() },
      isOwner = isOwner,
      isCurrentUser = userId == currentUser.value?.userId,
    )

  private fun UserAccessState.without(user: AccessItem): UserAccessState {
    if (this !is AccessLoaded) return this
    return AccessLoaded(
      users = users.filterNot { it.id == user.id }.toImmutableList(),
      available = (available + user).sortedWith(ORDER).toImmutableList(),
    )
  }

  private companion object {
    val ORDER: Comparator<AccessItem> =
      compareByDescending<AccessItem> { it.isOwner }
        .thenBy { (it.displayName ?: it.userName).lowercase() }
  }
}
