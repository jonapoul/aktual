package aktual.budget.home.vm

import aktual.budget.banksync.domain.BankSyncResult
import aktual.budget.db.BudgetDatabase
import aktual.budget.db.withoutResult
import aktual.budget.model.AccountId
import aktual.budget.model.AccountSyncSource
import aktual.budget.model.TransactionId
import aktual.core.model.BudgetServer
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.test.TestCalendar
import aktual.test.runDatabaseTest
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.datetime.LocalDate

class HomeViewModelBankSyncTest {
  @Test
  fun `Can bank sync with a server`() = runDatabaseTest { scope ->
    val viewModel = createHomeViewModel(scope, CALENDAR, server = SERVER)
    assertThat(viewModel.canBankSync).isTrue()
  }

  @Test
  fun `Can't bank sync without a server`() = runDatabaseTest { scope ->
    val viewModel = createHomeViewModel(scope, CALENDAR)
    assertThat(viewModel.canBankSync).isFalse()
  }

  @Test
  fun `Card is empty without linked accounts`() = runDatabaseTest { scope ->
    insertAccount("a", linked = false)
    val viewModel = createHomeViewModel(scope, CALENDAR, server = SERVER)

    viewModel.state.test { assertThat(awaitSettled().bankSync).isEqualTo(Empty) }
  }

  @Test
  fun `Linked accounts are listed`() = runDatabaseTest { scope ->
    insertAccount("a")
    insertAccount("b", linked = false)
    val viewModel = createHomeViewModel(scope, CALENDAR, server = SERVER)

    viewModel.state.test {
      assertThat(awaitBankSync()).all {
        prop(BankSyncCardState.Loaded::accounts)
          .containsExactly(
            SyncedAccount(AccountId("a"), "a", SyncStatus.Synced(Never)),
          )
        prop(BankSyncCardState.Loaded::canSync).isTrue()
        prop(BankSyncCardState.Loaded::syncing).isNull()
      }
    }
  }

  @Test
  fun `Can't sync from the card without a server`() = runDatabaseTest { scope ->
    insertAccount("a")
    val viewModel = createHomeViewModel(scope, CALENDAR)

    viewModel.state.test {
      assertThat(awaitBankSync()).prop(BankSyncCardState.Loaded::canSync).isFalse()
    }
  }

  @Test
  fun `Syncing an account starts only that account`() = runDatabaseTest { scope ->
    val bankSync = FakeBankSyncController()
    val viewModel = createHomeViewModel(scope, CALENDAR, server = SERVER, bankSync = bankSync)

    viewModel.syncAccount(AccountId("a"))

    assertThat(bankSync.started).containsExactly(setOf(AccountId("a")))
  }

  @Test
  fun `A running sync shows its progress`() = runDatabaseTest { scope ->
    insertAccount("a")
    insertAccount("b")
    insertAccount("c")
    val bankSync = FakeBankSyncController()
    val viewModel = createHomeViewModel(scope, CALENDAR, server = SERVER, bankSync = bankSync)

    viewModel.state.test {
      awaitBankSync()

      bankSync.running(
        pending = listOf(AccountId("b"), AccountId("c")),
        results = listOf(synced("a", added = 1)),
      )

      assertThat(awaitBankSync()).all {
        prop(BankSyncCardState.Loaded::syncing).isEqualTo(SyncingProgress(done = 1, total = 3))
        prop(BankSyncCardState.Loaded::summary)
          .isEqualTo(BankSyncHeadline.Syncing(SyncingProgress(done = 1, total = 3)))
        transform { it.accounts.map(SyncedAccount::status) }
          .containsExactly(
            SyncStatus.Synced(JustNow),
            SyncStatus.Syncing,
            SyncStatus.Waiting,
          )
      }
    }
  }

  @Test
  fun `A finished sync shows what it did`() = runDatabaseTest { scope ->
    insertAccount("a")
    val bankSync = FakeBankSyncController()
    val viewModel = createHomeViewModel(scope, CALENDAR, server = SERVER, bankSync = bankSync)

    viewModel.state.test {
      awaitBankSync()

      bankSync.finish(synced("a", added = 2, updated = 1))

      var card = awaitBankSync()
      while (card.result == null) card = awaitBankSync()
      // The added transactions aren't in the database, so there's nothing to link to
      assertThat(card.result).isEqualTo(SyncResult(added = 2, updated = 1, linked = null))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `A new sync hides the last one's result`() = runDatabaseTest { scope ->
    insertAccount("a")
    val bankSync = FakeBankSyncController()
    val viewModel = createHomeViewModel(scope, CALENDAR, server = SERVER, bankSync = bankSync)

    viewModel.state.test {
      awaitBankSync()
      bankSync.finish(synced("a", added = 2))
      var card = awaitBankSync()
      while (card.result == null) card = awaitBankSync()

      bankSync.running(pending = listOf(AccountId("a")))

      assertThat(awaitBankSync().result).isNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private suspend fun ReceiveTurbine<HomeState>.awaitBankSync(): BankSyncCardState.Loaded {
    val card = awaitSettled().bankSync
    assertThat(card).isInstanceOf<BankSyncCardState.Loaded>()
    return card as Loaded
  }

  private fun synced(id: String, added: Int = 0, updated: Int = 0) =
    BankSyncResult.Synced(
      account = AccountId(id),
      name = id,
      added = List(added) { TransactionId("$id-added-$it") },
      updated = List(updated) { TransactionId("$id-updated-$it") },
    )

  private suspend fun BudgetDatabase.insertAccount(id: String, linked: Boolean = true) =
    accountsQueries.withoutResult {
      insert(
        id = AccountId(id),
        account_id = if (linked) "remote-$id" else null,
        name = id,
        official_name = null,
        bank = null,
        offbudget = false,
        account_sync_source = if (linked) AccountSyncSource.SimpleFin else null,
      )
    }

  private companion object {
    val CALENDAR = TestCalendar(LocalDate(2026, 4, 1))
    val SERVER = BudgetServer.Remote(ServerUrl(Https, "test.server.com"), Token("token"))
  }
}
