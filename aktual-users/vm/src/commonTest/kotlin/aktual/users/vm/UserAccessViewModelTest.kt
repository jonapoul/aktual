package aktual.users.vm

import aktual.api.model.admin.AccessUser
import aktual.api.model.admin.AdminResponse
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.core.model.UserId
import aktual.test.TestBudgetLocalPreferences
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.viewModelContext
import aktual.users.domain.CurrentUser
import aktual.users.domain.CurrentUserHolder
import aktual.users.domain.OwnershipChanges
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class UserAccessViewModelTest {
  private val api = FakeUserAccessApi()
  private val currentUser = CurrentUserHolder()
  private val ownershipChanges = OwnershipChanges()

  @Test
  fun `Owner first, then users with access, the rest available`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(CAROL, BOB, ALICE, DAVE))
    currentUser.update { ME }

    createViewModel().state.test {
      assertThatNextEmissionIsEqualTo(AccessLoading)
      assertThatNextEmissionIsEqualTo(
        AccessLoaded(
          users = persistentListOf(ALICE_ITEM.copy(isCurrentUser = true), BOB_ITEM),
          available = persistentListOf(CAROL_ITEM, DAVE_ITEM),
        ),
      )
    }
  }

  @Test
  fun `Server without access endpoints`() = runTest {
    api.usersResponse = AdminResponse.Unsupported
    createViewModel().state.test {
      assertThatNextEmissionIsEqualTo(AccessLoading)
      assertThatNextEmissionIsEqualTo(AccessUnsupported)
    }
  }

  @Test
  fun `Budget not on the server`() = runTest {
    createViewModel(budget = null).state.test {
      assertThatNextEmissionIsEqualTo(AccessLoading)
      assertThatNextEmissionIsEqualTo(AccessNotSynced)
    }
  }

  @Test
  fun `Server refusal`() = runTest {
    api.usersResponse = AdminResponse.Failed(FileDenied)
    createViewModel().state.test {
      assertThatNextEmissionIsEqualTo(AccessLoading)
      assertThatNextEmissionIsEqualTo(AccessFailure("file-denied"))
    }
  }

  @Test
  fun `Granting access refreshes the list`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, CAROL))
    val viewModel = createViewModel()
    advanceUntilIdle()
    api.usersResponse = AdminResponse.Success(listOf(ALICE, CAROL.copy(hasAccess = true)))

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.grant()
      assertThatNextEmissionIsEqualTo(GrantAccess(persistentListOf(CAROL_ITEM)))
      viewModel.confirmGrant(CAROL_ITEM)
      assertThatNextEmissionIsEqualTo(
        GrantAccess(persistentListOf(CAROL_ITEM), busyId = CAROL_ITEM.id),
      )
      assertThatNextEmissionIsEqualTo(null)
    }

    assertThat(api.granted).containsExactly(BUDGET to CAROL_ITEM.id)
    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(
        AccessLoaded(persistentListOf(ALICE_ITEM, CAROL_ITEM), persistentListOf()),
      )
    }
  }

  @Test
  fun `Granting to a user who already has access closes the sheet`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, CAROL))
    api.grantResponse = AdminResponse.Failed(UserAlreadyHasAccess)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.grant()
      skipItems(1)
      viewModel.confirmGrant(CAROL_ITEM)
      skipItems(1)
      assertThatNextEmissionIsEqualTo(null)
    }
  }

  @Test
  fun `Failed grant shows why`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, CAROL))
    api.grantResponse = AdminResponse.Failed(FileDenied)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.grant()
      skipItems(1)
      viewModel.confirmGrant(CAROL_ITEM)
      skipItems(1)
      assertThatNextEmissionIsEqualTo(
        GrantAccess(persistentListOf(CAROL_ITEM), failure = ChangeFailure(FileDenied)),
      )
    }
  }

  @Test
  fun `Revoking access moves the user to available`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, BOB))
    val viewModel = createViewModel()
    advanceUntilIdle()
    api.usersResponse = AdminResponse.Success(listOf(ALICE, BOB.copy(hasAccess = false)))

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.revoke(BOB_ITEM)
      assertThatNextEmissionIsEqualTo(RevokeAccess(BOB_ITEM))
      viewModel.confirmRevoke()
      assertThatNextEmissionIsEqualTo(RevokeAccess(BOB_ITEM, isBusy = true))
      assertThatNextEmissionIsEqualTo(null)
    }

    assertThat(api.revoked).containsExactly(BUDGET to listOf(BOB_ITEM.id))
    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(
        AccessLoaded(persistentListOf(ALICE_ITEM), persistentListOf(BOB_ITEM)),
      )
    }
  }

  @Test
  fun `Failed revoke keeps the sheet open`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, BOB))
    api.revokeResponse = AdminResponse.Failed(NotAllDeleted)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.revoke(BOB_ITEM)
      skipItems(1)
      viewModel.confirmRevoke()
      skipItems(1)
      assertThatNextEmissionIsEqualTo(
        RevokeAccess(BOB_ITEM, failure = ChangeFailure(NotAllDeleted)),
      )
    }
  }

  @Test
  fun `Transfer candidates are everyone but the owner`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, BOB, CAROL))
    currentUser.update { ME }
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.transfer()
      assertThatNextEmissionIsEqualTo(
        TransferOwnership(persistentListOf(BOB_ITEM, CAROL_ITEM), losesAccess = false),
      )
    }
  }

  @Test
  fun `Admins stay on the screen after transferring`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, BOB))
    currentUser.update { ME }
    val viewModel = createViewModel()
    advanceUntilIdle()
    api.usersResponse =
      AdminResponse.Success(listOf(ALICE.copy(isOwner = false), BOB.copy(isOwner = true)))

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.transfer()
      val sheet = TransferOwnership(persistentListOf(BOB_ITEM), losesAccess = false)
      assertThatNextEmissionIsEqualTo(sheet)
      viewModel.selectOwner(BOB_ITEM)
      assertThatNextEmissionIsEqualTo(sheet.copy(selectedId = BOB_ITEM.id))
      viewModel.confirmTransfer()
      assertThatNextEmissionIsEqualTo(sheet.copy(selectedId = BOB_ITEM.id, isBusy = true))
      assertThatNextEmissionIsEqualTo(null)
    }

    assertThat(api.transferred).containsExactly(BUDGET to BOB_ITEM.id)
    ownershipChanges.test { assertThatNextEmissionIsEqualTo(1) }
    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(
        AccessLoaded(
          users = persistentListOf(BOB_ITEM.copy(isOwner = true)),
          available = persistentListOf(ALICE_ITEM.copy(isOwner = false, isCurrentUser = true)),
        ),
      )
    }
    viewModel.lostAccess.test { expectNoEvents() }
  }

  @Test
  fun `Owners who aren't admins lose access after transferring`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, BOB))
    currentUser.update { ME.copy(role = Basic) }
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.transfer()
      assertThatNextEmissionIsEqualTo(
        TransferOwnership(persistentListOf(BOB_ITEM), losesAccess = true),
      )
      viewModel.selectOwner(BOB_ITEM)
      skipItems(1)
      viewModel.confirmTransfer()
      skipItems(1)
      assertThatNextEmissionIsEqualTo(null)
    }

    viewModel.lostAccess.test { awaitItem() }
    ownershipChanges.test { assertThatNextEmissionIsEqualTo(1) }
  }

  @Test
  fun `Failed transfer shows why`() = runTest {
    api.usersResponse = AdminResponse.Success(listOf(ALICE, BOB))
    api.transferResponse = AdminResponse.Failed(NewUserNotFound)
    currentUser.update { ME }
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.sheet.test {
      assertThatNextEmissionIsEqualTo(null)
      viewModel.transfer()
      skipItems(1)
      viewModel.selectOwner(BOB_ITEM)
      skipItems(1)
      viewModel.confirmTransfer()
      skipItems(1)
      assertThatNextEmissionIsEqualTo(
        TransferOwnership(
          persistentListOf(BOB_ITEM),
          losesAccess = false,
          selectedId = BOB_ITEM.id,
          failure = ChangeFailure(NewUserNotFound),
        ),
      )
    }

    ownershipChanges.test { assertThatNextEmissionIsEqualTo(0) }
  }

  private fun TestScope.createViewModel(budget: BudgetId? = BUDGET) =
    UserAccessViewModel(
      api = api,
      localPreferences = TestBudgetLocalPreferences(DbMetadata(cloudFileId = budget)),
      currentUser = currentUser,
      ownershipChanges = ownershipChanges,
      viewModelContext = viewModelContext,
    )

  private companion object {
    val BUDGET = BudgetId("budget-1")

    val ALICE = AccessUser(UserId("a"), "alice", "Alice", hasAccess = false, isOwner = true)
    val BOB = AccessUser(UserId("b"), "bob", displayName = "", hasAccess = true, isOwner = false)
    val CAROL = AccessUser(UserId("c"), "carol", "Carol", hasAccess = false, isOwner = false)
    val DAVE = AccessUser(UserId("d"), "dave", null, hasAccess = false, isOwner = false)

    val ALICE_ITEM =
      AccessItem(UserId("a"), "alice", "Alice", isOwner = true, isCurrentUser = false)
    val BOB_ITEM = AccessItem(UserId("b"), "bob", null, isOwner = false, isCurrentUser = false)
    val CAROL_ITEM =
      AccessItem(UserId("c"), "carol", "Carol", isOwner = false, isCurrentUser = false)
    val DAVE_ITEM = AccessItem(UserId("d"), "dave", null, isOwner = false, isCurrentUser = false)

    val ME =
      CurrentUser(
        userId = UserId("a"),
        userName = "alice",
        displayName = "Alice",
        role = Admin,
        isMultiUser = true,
        loginMethod = OpenId,
      )
  }
}
