package aktual.budget.accounts.vm

import aktual.budget.accounts.vm.manage.AccountGroupItem
import aktual.budget.db.BudgetDatabase
import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.AccountGroupDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.DatabaseTables.ACCOUNTS
import aktual.budget.db.dao.DatabaseTables.TRANSACTIONS
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.db.withoutResult
import aktual.budget.model.AccountId
import aktual.budget.model.LocalChange
import aktual.budget.model.MessageValue
import aktual.budget.model.localChange
import aktual.budget.transactions.domain.TransactionWriterImpl
import aktual.budget.utils.BudgetSync
import aktual.test.TestBudgetSync
import aktual.test.TestCalendar
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.runDatabaseTest
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.datetime.LocalDate
import org.junit.Test

class CreateAccountViewModelTest {
  @Test
  fun `Can't create without a name`() = runDatabaseTest { scope ->
    val viewModel = createViewModel(scope)

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(CreateAccountState())

      viewModel.setName("Savings")
      assertThatNextEmissionIsEqualTo(CreateAccountState(canCreate = true))

      viewModel.setName("  ")
      assertThatNextEmissionIsEqualTo(CreateAccountState())
    }
  }

  @Test
  fun `A name another account has is a duplicate, even a closed one`() = runDatabaseTest { scope ->
    insertAccount("a", name = "Savings")
    insertAccount("b", name = "Old card")
    accountsQueries.withoutResult { closeAccount(AccountId("b")) }
    val viewModel = createViewModel(scope)

    viewModel.state.test {
      skipItems(1)

      viewModel.setName(" Savings ")
      assertThatNextEmissionIsEqualTo(CreateAccountState(duplicateName = "Savings"))

      viewModel.setName("Old card")
      assertThatNextEmissionIsEqualTo(CreateAccountState(duplicateName = "Old card"))

      viewModel.setName("savings")
      assertThatNextEmissionIsEqualTo(CreateAccountState(canCreate = true))
    }
  }

  @Test
  fun `Can't create with a balance that isn't a number`() = runDatabaseTest { scope ->
    val viewModel = createViewModel(scope)
    viewModel.setName("Savings")

    viewModel.state.test {
      skipItems(1)

      viewModel.setBalance("12a")
      assertThatNextEmissionIsEqualTo(CreateAccountState(isBalanceValid = false))

      viewModel.setBalance("100 + 20")
      assertThatNextEmissionIsEqualTo(CreateAccountState(canCreate = true))
    }
  }

  @Test
  fun `Can't create with a balance that reads two ways`() = runDatabaseTest { scope ->
    val viewModel = createViewModel(scope)
    viewModel.setName("Savings")

    viewModel.state.test {
      skipItems(1)

      viewModel.setBalance("12.345")
      assertThatNextEmissionIsEqualTo(CreateAccountState(isBalanceValid = false))

      viewModel.setBalance("12,345")
      assertThatNextEmissionIsEqualTo(CreateAccountState(canCreate = true))
    }
  }

  @Test
  fun `Creating sends the account with its starting balance`() = runDatabaseTest { scope ->
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)
    viewModel.setName(" Credit card ")
    viewModel.setBalance("120.50")
    viewModel.setNegative(true)

    viewModel.events.test {
      viewModel.create()
      assertThatNextEmissionIsEqualTo(CreateAccountEvent.Created(AccountId("id-1")))
    }

    assertThat(sync.changes).all {
      contains(localChange(ACCOUNTS, "id-1", "name", "Credit card"))
      contains(localChange(ACCOUNTS, "id-1", "offbudget", false))
    }
    assertThat(sync.changes.values(TRANSACTIONS, "amount"))
      .containsExactly(MessageValue.Number(-12050))
  }

  @Test
  fun `Created waits for the screen, and creating again does nothing`() = runDatabaseTest { scope ->
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)
    viewModel.setName("Savings")

    viewModel.create()
    scope.advanceUntilIdle()
    viewModel.create()
    scope.advanceUntilIdle()

    viewModel.events.test {
      assertThatNextEmissionIsEqualTo(CreateAccountEvent.Created(AccountId("id-1")))
      expectNoEvents()
    }
    assertThat(sync.changes.values(ACCOUNTS, "name")).hasSize(1)
  }

  @Test
  fun `Creating off budget with no balance adds no transaction`() = runDatabaseTest { scope ->
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)
    viewModel.setName("House")
    viewModel.setOffBudget(true)

    viewModel.events.test {
      viewModel.create()
      assertThatNextEmissionIsEqualTo(CreateAccountEvent.Created(AccountId("id-1")))
    }

    assertThat(sync.changes).contains(localChange(ACCOUNTS, "id-1", "offbudget", true))
    assertThat(sync.changes.values(TRANSACTIONS, "amount")).isEmpty()
  }

  @Test
  fun `Creating in a group puts the account in it`() = runAccountsTest {
    val everyday = writer.createGroup("Everyday")
    val viewModel = createViewModel()

    viewModel.state.test {
      assertThat(awaitItem().groups).isEmpty()
      assertThat(awaitItem().groups)
        .isEqualTo(persistentListOf(AccountGroupItem(everyday, "Everyday")))

      viewModel.setName("Cash")
      viewModel.setGroup(everyday)
      cancelAndIgnoreRemainingEvents()
    }

    viewModel.events.test {
      viewModel.create()
      val id = (awaitItem() as Created).id
      assertThat(accountDao[id]?.account_group_id).isEqualTo(everyday)
    }
  }

  @Test
  fun `A group deleted after picking it creates the account ungrouped`() = runAccountsTest {
    val everyday = writer.createGroup("Everyday")
    val viewModel = createViewModel()
    viewModel.setName("Cash")
    viewModel.setGroup(everyday)
    scope.advanceUntilIdle()

    writer.deleteGroup(everyday)
    scope.advanceUntilIdle()
    assertThat(viewModel.state.value.group).isNull()

    viewModel.events.test {
      viewModel.create()
      val id = (awaitItem() as Created).id
      assertThat(accountDao[id]?.account_group_id).isNull()
    }
  }

  @Test
  fun `A failed create shows its error until dismissed`() = runDatabaseTest { scope ->
    val viewModel = createViewModel(scope, FailingBudgetSync)

    viewModel.state.test {
      assertThatNextEmissionIsEqualTo(CreateAccountState())
      viewModel.setName("Savings")
      assertThatNextEmissionIsEqualTo(CreateAccountState(canCreate = true))

      viewModel.create()
      assertThatNextEmissionIsEqualTo(CreateAccountState(canCreate = true, saveError = "Offline"))

      viewModel.dismissSaveError()
      assertThatNextEmissionIsEqualTo(CreateAccountState(canCreate = true))
    }
  }

  private fun BudgetDatabase.createViewModel(
    scope: TestScope,
    sync: BudgetSync = TestBudgetSync(),
  ): CreateAccountViewModel {
    val accountDao = AccountDao(this)
    var nextId = 1
    return CreateAccountViewModel(
      writer =
        TransactionWriterImpl(
          budgetSync = sync,
          accountDao = accountDao,
          categoryDao = CategoryDao(this),
          payeeDao = PayeeDao(this),
          transactionDao = TransactionDao(this),
          categoryLearner = {},
          uuidGenerator = { "id-${nextId++}" },
          clock = Clock.System,
        ),
      accountDao = accountDao,
      groupDao = AccountGroupDao(this),
      calendar = TestCalendar(LocalDate(2026, 10, 24)),
      formatPreferences = FakeBudgetFormatPreferences(),
      viewModelContext = scope.viewModelContext,
    )
  }

  private fun AccountsTestScope.createViewModel() =
    track(
      CreateAccountViewModel(
        writer = transactions,
        accountDao = accountDao,
        groupDao = groupDao,
        calendar = TestCalendar(LocalDate(2026, 10, 24)),
        formatPreferences = FakeBudgetFormatPreferences(),
        viewModelContext = scope.viewModelContext,
      ),
    )

  private suspend fun BudgetDatabase.insertAccount(id: String, name: String) =
    accountsQueries.withoutResult {
      insert(
        id = AccountId(id),
        account_id = null,
        name = name,
        official_name = null,
        bank = null,
        offbudget = false,
        account_sync_source = null,
      )
    }

  private fun List<LocalChange>.values(dataset: String, column: String): List<MessageValue> =
    filter {
      it.dataset == dataset && it.column == column
    }
    .map { it.value }

  private object FailingBudgetSync : BudgetSync {
    override suspend fun invoke(changes: List<LocalChange>) = error("Offline")

    override fun schedule() = Unit
  }
}
