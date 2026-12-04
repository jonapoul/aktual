package aktual.users.vm

import aktual.api.client.UsersApi
import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId
import aktual.core.model.PossibleRole
import aktual.core.utils.runCatchingCancellable
import aktual.di.LoggedInScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.users.domain.CurrentUserHolder
import alakazam.kotlin.requireMessage
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The server's users, for admins on multi-user servers to add, edit or delete.
 *
 * See packages/desktop-client/src/components/admin/UserDirectory/UserDirectory.tsx
 */
@Stable
@ViewModelKey
@ContributesIntoMap(LoggedInScope::class)
class UsersViewModel
internal constructor(
  private val api: UsersApi,
  private val currentUser: CurrentUserHolder,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableState = MutableStateFlow<UsersState>(Loading)
  private val mutableSheet = MutableStateFlow<UsersSheet?>(null)
  private var loadJob: Job? = null

  val state: StateFlow<UsersState> = mutableState.asStateFlow()
  val sheet: StateFlow<UsersSheet?> = mutableSheet.asStateFlow()

  init {
    reload()
  }

  fun reload() = load(showLoading = true)

  // Without the loading state, so a change doesn't flash shimmers over the list
  private fun refresh() = load(showLoading = false)

  private fun load(showLoading: Boolean) {
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      if (showLoading) mutableState.update { Loading }
      val state = fetch()
      mutableState.update { state }
    }
  }

  fun add() {
    mutableSheet.update { EditUser() }
  }

  fun edit(user: UserItem) {
    mutableSheet.update { EditUser(user) }
  }

  fun save(userName: String, displayName: String, role: PossibleRole, isEnabled: Boolean) {
    val sheet = mutableSheet.value as? EditUser ?: return
    if (sheet.isBusy) return
    mutableSheet.update { sheet.copy(isBusy = true, failure = null) }

    val user = sheet.user
    val isOwner = user?.isOwner == true
    val name = userName.trim()
    val display = displayName.trim().ifEmpty { null }
    // The server owner stays an enabled admin
    val savedRole = if (isOwner) PossibleRole.Admin else role
    val enabled = isOwner || isEnabled

    viewModelScope.launch {
      val target = user ?: create(sheet, name, display, enabled, savedRole) ?: return@launch
      val response =
        request("saving") {
          api.update(UpdateUserRequest(target.id, name, display, enabled, savedRole))
        }

      if (response is Success) {
        if (target.isCurrentUser) {
          currentUser.update { it?.copy(userName = name, displayName = display, role = savedRole) }
        }
        mutableSheet.update { null }
        refresh()
      } else {
        // After a create this edits the new user, so a retry doesn't add them again
        showFailure(EditUser(target, failure = ChangeFailure((response as? Failed)?.reason)))
        if (user == null) refresh()
      }
    }
  }

  // Servers before actualbudget/actual#9710 ignore the role on create, so save() sets it after
  private suspend fun create(
    sheet: EditUser,
    name: String,
    display: String?,
    enabled: Boolean,
    role: PossibleRole,
  ): UserItem? {
    val response =
      request("creating") { api.create(CreateUserRequest(name, display, enabled, role)) }
    if (response !is Success) {
      showFailure(sheet.copy(failure = ChangeFailure((response as? Failed)?.reason)))
      return null
    }
    return UserItem(
      id = response.data,
      userName = name,
      displayName = display,
      role = null,
      isEnabled = enabled,
      isOwner = false,
      isCurrentUser = false,
    )
  }

  private suspend fun <T> request(
    action: String,
    block: suspend () -> AdminResponse<T>,
  ): AdminResponse<T>? =
    runCatchingCancellable(
      attempt = { block() },
      onFailure = { e ->
        log.e(e) { "Failed $action user" }
        null
      },
    )

  fun delete(user: UserItem) {
    mutableSheet.update { DeleteUser(user) }
  }

  fun confirmDelete() {
    val sheet = mutableSheet.value as? DeleteUser ?: return
    if (sheet.isBusy) return
    mutableSheet.update { sheet.copy(isBusy = true, failure = null) }

    viewModelScope.launch {
      val response =
        runCatchingCancellable(
          attempt = { api.delete(listOf(sheet.user.id)) },
          onFailure = { e ->
            log.e(e) { "Failed deleting user" }
            null
          },
        )

      if (response is Success) {
        mutableSheet.update { null }
        // Drop them straight away so the row animates out, then catch up with the server
        mutableState.update { state -> state.without(sheet.user.id) }
        refresh()
      } else {
        showFailure(sheet.copy(failure = ChangeFailure((response as? Failed)?.reason)))
      }
    }
  }

  fun dismissSheet() {
    mutableSheet.update { null }
  }

  // Leaves the sheet closed if it was dismissed while the request ran
  private fun showFailure(sheet: UsersSheet) {
    mutableSheet.update { current -> current?.let { sheet } }
  }

  private suspend fun fetch(): UsersState =
    runCatchingCancellable(
      attempt = {
        when (val response = api.list()) {
          is Success -> {
            val users = response.data.map { it.toItem() }.sortedWith(USER_ORDER)
            if (users.isEmpty()) Empty else Loaded(users.toImmutableList())
          }

          is Failed -> Failure(response.reason?.reason)
          AdminResponse.Unsupported -> Unsupported
        }
      },
      onFailure = { e ->
        log.e(e) { "Failed loading users" }
        Failure(e.requireMessage())
      },
    )

  private fun UsersState.without(id: UserId): UsersState {
    if (this !is Loaded) return this
    val remaining = users.filterNot { it.id == id }
    return if (remaining.isEmpty()) Empty else Loaded(remaining.toImmutableList())
  }

  private fun User.toItem() =
    UserItem(
      id = id,
      userName = userName,
      displayName = displayName?.takeIf { it.isNotBlank() },
      role = role,
      isEnabled = isEnabled,
      isOwner = isOwner,
      isCurrentUser = id.value == currentUser.value?.userId,
    )

  private companion object {
    val USER_ORDER: Comparator<UserItem> =
      compareByDescending<UserItem> { it.isOwner }
        .thenBy { (it.displayName ?: it.userName).lowercase() }
  }
}
