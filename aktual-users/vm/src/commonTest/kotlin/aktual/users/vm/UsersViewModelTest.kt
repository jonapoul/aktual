package aktual.users.vm

import aktual.api.model.admin.AdminResponse
import aktual.api.model.admin.CreateUserRequest
import aktual.api.model.admin.UpdateUserRequest
import aktual.api.model.admin.User
import aktual.api.model.admin.UserId
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import aktual.users.domain.CurrentUser
import aktual.users.domain.CurrentUserHolder
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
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

  @Test
  fun `Adding a user`() = runTest {
    val viewModel = createViewModel()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.add()
      assertThatNextEmissionIsEqualTo(EditUser())
      viewModel.save(" dave ", displayName = " ", role = Admin, isEnabled = true)
      assertThatNextEmissionIsEqualTo(EditUser(isBusy = true))
      assertThatNextEmissionIsEqualTo(null)
    }
    assertThat(api.created)
      .containsExactly(
        CreateUserRequest(userName = "dave", displayName = null, isEnabled = true, role = Admin),
      )
  }

  @Test
  fun `Adding a user sets their role again, for servers that ignore it on create`() = runTest {
    val viewModel = createViewModel()

    viewModel.add()
    viewModel.save("dave", displayName = "", role = Admin, isEnabled = true)
    advanceUntilIdle()

    assertThat(api.updated)
      .containsExactly(
        UpdateUserRequest(
          id = UserId("new-id"),
          userName = "dave",
          displayName = null,
          isEnabled = true,
          role = Admin,
        ),
      )
  }

  @Test
  fun `Failing to set a new user's role edits them on retry`() = runTest {
    api.updateResponse = AdminResponse.Failed(reason = null)
    val viewModel = createViewModel()

    viewModel.add()
    viewModel.save("dave", displayName = "", role = Admin, isEnabled = true)
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(
        EditUser(
          user =
            UserItem(
              id = UserId("new-id"),
              userName = "dave",
              displayName = null,
              role = null,
              isEnabled = true,
              isOwner = false,
              isCurrentUser = false,
            ),
          failure = ChangeFailure(reason = null),
        ),
      )
    }
    assertThat(api.created.size).isEqualTo(1)
  }

  @Test
  fun `Adding a user that already exists keeps the sheet open`() = runTest {
    api.createResponse = AdminResponse.Failed(UserAlreadyExists)
    val viewModel = createViewModel()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.add()
      assertThatNextEmissionIsEqualTo(EditUser())
      viewModel.save("bob", displayName = "", role = Basic, isEnabled = true)
      assertThatNextEmissionIsEqualTo(EditUser(isBusy = true))
      assertThatNextEmissionIsEqualTo(EditUser(failure = ChangeFailure(UserAlreadyExists)))
    }
  }

  @Test
  fun `Editing a user`() = runTest {
    val viewModel = createViewModel()

    viewModel.edit(CAROL_ITEM)
    viewModel.save("carol", displayName = "Caz", role = Admin, isEnabled = false)
    advanceUntilIdle()

    viewModel.sheet.test { assertThatNextEmissionIsEqualTo(null) }
    assertThat(api.updated)
      .containsExactly(
        UpdateUserRequest(
          id = UserId("carol-id"),
          userName = "carol",
          displayName = "Caz",
          isEnabled = false,
          role = Admin,
        ),
      )
  }

  @Test
  fun `The owner stays an enabled admin`() = runTest {
    val viewModel = createViewModel()

    viewModel.edit(ALICE_ITEM)
    viewModel.save("alice", displayName = "Alice", role = Basic, isEnabled = false)
    advanceUntilIdle()

    assertThat(api.updated.single())
      .isEqualTo(
        UpdateUserRequest(
          id = UserId("alice-id"),
          userName = "alice",
          displayName = "Alice",
          isEnabled = true,
          role = Admin,
        ),
      )
  }

  @Test
  fun `Editing yourself updates the current user`() = runTest {
    currentUser.update { ME }
    val viewModel = createViewModel()

    viewModel.edit(ALICE_ITEM.copy(isCurrentUser = true))
    viewModel.save("alice2", displayName = "Ally", role = Admin, isEnabled = true)
    advanceUntilIdle()

    currentUser.test {
      assertThatNextEmissionIsEqualTo(ME.copy(userName = "alice2", displayName = "Ally"))
    }
  }

  @Test
  fun `Saving without a connection`() = runTest {
    api.updateResponse = AdminResponse.Unsupported
    val viewModel = createViewModel()

    viewModel.edit(CAROL_ITEM)
    viewModel.save("carol", displayName = "Carol", role = Basic, isEnabled = true)
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(EditUser(CAROL_ITEM, failure = ChangeFailure(reason = null)))
    }
  }

  @Test
  fun `Deleting a user`() = runTest {
    api.listResponse = AdminResponse.Success(listOf(BOB))
    val viewModel = createViewModel()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.delete(BOB_ITEM)
      assertThatNextEmissionIsEqualTo(DeleteUser(BOB_ITEM))
      api.listResponse = AdminResponse.Success(emptyList())
      viewModel.confirmDelete()
      assertThatNextEmissionIsEqualTo(DeleteUser(BOB_ITEM, isBusy = true))
      assertThatNextEmissionIsEqualTo(null)
    }
    assertThat(api.deleted).containsExactly(listOf(UserId("bob-id")))
    viewModel.state.test { assertThatNextEmissionIsEqualTo(Empty) }
  }

  @Test
  fun `Deleting a user removes them without reloading`() = runTest {
    api.listResponse = AdminResponse.Success(listOf(BOB, CAROL))
    val viewModel = createViewModel()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(BOB_ITEM, CAROL_ITEM)))

      api.listResponse = AdminResponse.Success(listOf(CAROL))
      viewModel.delete(BOB_ITEM)
      viewModel.confirmDelete()
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(CAROL_ITEM)))
      expectNoEvents()
    }
  }

  @Test
  fun `Saving a user refreshes without reloading`() = runTest {
    api.listResponse = AdminResponse.Success(listOf(CAROL))
    val viewModel = createViewModel()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(CAROL_ITEM)))

      api.listResponse = AdminResponse.Success(listOf(CAROL.copy(displayName = "Caz")))
      viewModel.edit(CAROL_ITEM)
      viewModel.save("carol", displayName = "Caz", role = Basic, isEnabled = true)
      assertThatNextEmissionIsEqualTo(
        Loaded(persistentListOf(CAROL_ITEM.copy(displayName = "Caz"))),
      )
    }
  }

  @Test
  fun `A failure after dismissing doesn't reopen the sheet`() = runTest {
    api.updateResponse = AdminResponse.Failed(reason = null)
    val viewModel = createViewModel()

    viewModel.edit(CAROL_ITEM)
    viewModel.save("carol", displayName = "Carol", role = Basic, isEnabled = true)
    viewModel.dismissSheet()
    advanceUntilIdle()

    viewModel.sheet.test { assertThatNextEmissionIsEqualTo(null) }
  }

  @Test
  fun `A new user shows in the list even if setting their role fails`() = runTest {
    api.updateResponse = AdminResponse.Failed(reason = null)
    val viewModel = createViewModel()

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(Loading)
      assertThatNextEmissionIsEqualTo(Empty)

      api.listResponse = AdminResponse.Success(listOf(CAROL))
      viewModel.add()
      viewModel.save("carol", displayName = "Carol", role = Basic, isEnabled = true)
      assertThatNextEmissionIsEqualTo(Loaded(persistentListOf(CAROL_ITEM)))
    }
  }

  @Test
  fun `Failing to delete a user keeps the sheet open`() = runTest {
    api.deleteResponse = AdminResponse.Failed(NotAllDeleted)
    val viewModel = createViewModel()

    viewModel.delete(BOB_ITEM)
    viewModel.confirmDelete()
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(DeleteUser(BOB_ITEM, failure = ChangeFailure(NotAllDeleted)))
    }
  }

  private fun TestScope.createViewModel() =
    UsersViewModel(api = api, currentUser = currentUser, viewModelContext = viewModelContext)

  companion {
    private val ALICE =
      User(
        id = UserId("alice-id"),
        userName = "alice",
        displayName = "Alice",
        isEnabled = true,
        isOwner = true,
        role = Admin,
      )

    // Blank display names fall back to the username
    private val BOB =
      User(
        id = UserId("bob-id"),
        userName = "bob",
        displayName = " ",
        isEnabled = false,
        isOwner = false,
        role = null,
      )

    private val CAROL =
      User(
        id = UserId("carol-id"),
        userName = "carol",
        displayName = "Carol",
        isEnabled = true,
        isOwner = false,
        role = Basic,
      )

    private val ALICE_ITEM =
      UserItem(
        id = UserId("alice-id"),
        userName = "alice",
        displayName = "Alice",
        role = Admin,
        isEnabled = true,
        isOwner = true,
        isCurrentUser = false,
      )

    private val BOB_ITEM =
      UserItem(
        id = UserId("bob-id"),
        userName = "bob",
        displayName = null,
        role = null,
        isEnabled = false,
        isOwner = false,
        isCurrentUser = false,
      )

    private val CAROL_ITEM =
      UserItem(
        id = UserId("carol-id"),
        userName = "carol",
        displayName = "Carol",
        role = Basic,
        isEnabled = true,
        isOwner = false,
        isCurrentUser = false,
      )

    private val ME =
      CurrentUser(
        userId = "alice-id",
        userName = "alice",
        displayName = "Alice",
        role = Admin,
        isMultiUser = true,
      )
  }
}
