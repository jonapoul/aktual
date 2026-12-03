package aktual.users.vm

import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import aktual.users.domain.CurrentUser
import aktual.users.domain.CurrentUserHolder
import app.cash.turbine.test
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class UsersViewModelTest {
  private val api = FakeUsersApi()
  private val currentUser = CurrentUserHolder()

  @Test
  fun `Owner first, then by name`() = runTest {
    api.listResponse = AdminResponse.Success(listOf(BOB, CAROL, ALICE))
    currentUser.update { ME }

    createViewModel().state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(
        Loaded(
          persistentListOf(
            ALICE_ITEM.copy(isCurrentUser = true),
            BOB_ITEM,
            CAROL_ITEM,
          ),
        ),
      )
    }
  }

  @Test
  fun `No users`() = runTest {
    createViewModel().state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Empty)
    }
  }

  @Test
  fun `Server without user admin`() = runTest {
    api.listResponse = AdminResponse.Unsupported
    createViewModel().state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Unsupported)
    }
  }

  @Test
  fun `Server refusal`() = runTest {
    api.listResponse = AdminResponse.Failed(Unauthorized)
    createViewModel().state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Failure("unauthorized"))
    }
  }

  @Test
  fun `Reload after a failure`() = runTest {
    api.listResponse = AdminResponse.Failed(reason = null)
    val viewModel = createViewModel()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Failure(null))

      api.listResponse = AdminResponse.Success(listOf(BOB))
      viewModel.reload()
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(BOB_ITEM)))
    }
  }

  private fun TestScope.createViewModel() =
    UsersViewModel(api = api, currentUser = currentUser, viewModelContext = viewModelContext)

  private companion object {
    val ALICE =
      User(
        id = UserId("alice-id"),
        userName = "alice",
        displayName = "Alice",
        isEnabled = true,
        isOwner = true,
        role = Admin,
      )

    // Blank display names fall back to the username
    val BOB =
      User(
        id = UserId("bob-id"),
        userName = "bob",
        displayName = " ",
        isEnabled = false,
        isOwner = false,
        role = null,
      )

    val CAROL =
      User(
        id = UserId("carol-id"),
        userName = "carol",
        displayName = "Carol",
        isEnabled = true,
        isOwner = false,
        role = Basic,
      )

    val ALICE_ITEM =
      UserItem(
        id = UserId("alice-id"),
        userName = "alice",
        displayName = "Alice",
        role = Admin,
        isEnabled = true,
        isOwner = true,
        isCurrentUser = false,
      )

    val BOB_ITEM =
      UserItem(
        id = UserId("bob-id"),
        userName = "bob",
        displayName = null,
        role = null,
        isEnabled = false,
        isOwner = false,
        isCurrentUser = false,
      )

    val CAROL_ITEM =
      UserItem(
        id = UserId("carol-id"),
        userName = "carol",
        displayName = "Carol",
        role = Basic,
        isEnabled = true,
        isOwner = false,
        isCurrentUser = false,
      )

    val ME =
      CurrentUser(
        userId = "alice-id",
        userName = "alice",
        displayName = "Alice",
        role = Admin,
        isMultiUser = true,
      )
  }
}
