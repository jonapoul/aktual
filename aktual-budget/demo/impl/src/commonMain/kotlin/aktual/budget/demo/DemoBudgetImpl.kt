package aktual.budget.demo

import aktual.budget.db.SqlDriverFactory
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.utils.BudgetFiles
import aktual.core.utils.Calendar
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.UuidGenerator
import aktual.di.AppScope
import aktual.di.BudgetGraph
import aktual.di.Initializable
import aktual.di.RunLevelController
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding<DemoBudget>())
@ContributesIntoSet(AppScope::class, binding<@ForScope(AppScope::class) Initializable>())
class DemoBudgetImpl
internal constructor(
  private val files: BudgetFiles,
  private val driverFactory: SqlDriverFactory,
  private val runLevelController: RunLevelController,
  private val calendar: Calendar,
  private val contexts: CoroutineContexts,
  private val uuidGenerator: UuidGenerator,
) : DemoBudget, Initializable {
  override fun initialize() {
    // Clear out anything left behind if the app was killed with the demo open
    delete()
  }

  override suspend fun open(): BudgetGraph {
    val metadata = DbMetadata(budgetName = DEMO_BUDGET_NAME, id = ID.value)
    withContext(contexts.io) {
      delete()
      val bytes = Res.readBytes(DEMO_DATABASE_PATH)
      files.fileSystem.write(files.database(ID, server = null, mkdirs = true)) { write(bytes) }
      files.writeMetadata(ID, server = null, metadata)
      driverFactory.create(ID, server = null).use { driver ->
        driver.shiftDemoDates(from = driver.demoGeneratedOn(), to = calendar.today())
        driver.linkDemoBankAccounts(uuidGenerator)
      }
    }
    log.i { "Opening demo budget" }
    return runLevelController.onOfflineBudget(ID, metadata)
  }

  override suspend fun close() {
    log.i { "Closing demo budget" }
    runLevelController.onBudgetClosed()
    withContext(contexts.io) { delete() }
  }

  private fun delete() = files.fileSystem.deleteRecursively(files.directory(ID, server = null))

  private companion object {
    val ID = BudgetId.Demo
    const val DEMO_BUDGET_NAME = "Demo Budget"
    const val DEMO_DATABASE_PATH = "files/demo-budget.sqlite"
  }
}
