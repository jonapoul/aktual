package aktual.di

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.utils.BudgetLocalPreferences
import aktual.budget.utils.BudgetSync
import aktual.budget.utils.BudgetUploader
import aktual.core.model.BudgetServer
import app.cash.sqldelight.db.SqlDriver
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.OnGraphClose
import dev.zacsweers.metro.Provides

@GraphExtension(BudgetScope::class)
interface BudgetGraph : AktualGraph {
  val id: BudgetId
  val server: BudgetServer
  val budgetSync: BudgetSync
  val localPreferences: BudgetLocalPreferences
  val uploader: BudgetUploader

  override val coroutineScope: BudgetCoroutineScope

  @OnGraphClose fun closeDriver(driver: SqlDriver) = driver.close()

  @GraphExtension.Factory
  @ContributesTo(AppScope::class)
  fun interface Factory {
    fun create(
      @Provides id: BudgetId,
      @Provides server: BudgetServer,
      @Provides metadata: DbMetadata,
      @Provides driver: SqlDriver,
    ): BudgetGraph
  }
}
