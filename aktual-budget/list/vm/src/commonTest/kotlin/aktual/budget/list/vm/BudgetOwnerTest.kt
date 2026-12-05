package aktual.budget.list.vm

import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.BudgetUserWithAccess
import aktual.core.model.UserId
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class BudgetOwnerTest {
  @Test
  fun `No owner without a current user`() {
    assertThat(remote(owner = BOB.userId, BOB).otherOwner(currentUserId = null)).isNull()
  }

  @Test
  fun `No owner when it's the current user`() {
    assertThat(remote(owner = ME.value, BOB.copy(isOwner = false)).otherOwner(ME)).isNull()
  }

  @Test
  fun `No owner for budgets the server doesn't know about`() {
    val local = Budget.Local(BudgetId("local"), "Local", hasKey = false, encryptKeyId = null)
    assertThat(local.otherOwner(ME)).isNull()
  }

  @Test
  fun `Owner's display name`() {
    assertThat(remote(owner = BOB.userId, BOB).otherOwner(ME))
      .isEqualTo(BudgetOwner.Named("Bob Smith"))
  }

  @Test
  fun `Owner's user name without a display name`() {
    assertThat(remote(owner = BOB.userId, BOB.copy(displayName = " ")).otherOwner(ME))
      .isEqualTo(BudgetOwner.Named("bob"))
  }

  @Test
  fun `Owner's user name with a null display name`() {
    assertThat(remote(owner = BOB.userId, BOB.copy(displayName = null)).otherOwner(ME))
      .isEqualTo(BudgetOwner.Named("bob"))
  }

  @Test
  fun `Anonymous owner is the server`() {
    assertThat(
        remote(owner = "", BOB.copy(userId = "", userName = "")).otherOwner(ME),
      )
      .isEqualTo(Server)
  }

  @Test
  fun `No owner in the user list is unassigned`() {
    assertThat(remote(owner = null, BOB.copy(isOwner = false)).otherOwner(ME)).isEqualTo(Unassigned)
  }

  private fun remote(owner: String?, vararg users: BudgetUserWithAccess) =
    Budget.Remote(
      name = "Budget",
      hasKey = false,
      encryptKeyId = null,
      cloudFileId = BudgetId("cloud"),
      groupId = "group",
      owner = owner,
      usersWithAccess = persistentListOf(*users),
    )

  private companion object {
    val ME = UserId("user-1")
    val BOB =
      BudgetUserWithAccess(
        userId = "user-2",
        userName = "bob",
        displayName = "Bob Smith",
        isOwner = true,
      )
  }
}
