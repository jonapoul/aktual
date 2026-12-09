package aktual.budget.rules.domain

import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.AccountGroupDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.CategoryGroupDao
import aktual.budget.db.dao.PayeeDao
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesBinding
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest

@ContributesBinding(BudgetScope::class)
class ConditionEntitiesLoaderImpl(
  private val accounts: AccountDao,
  private val accountGroups: AccountGroupDao,
  private val categories: CategoryDao,
  private val categoryGroups: CategoryGroupDao,
  private val payees: PayeeDao,
) : ConditionEntitiesLoader {

  override fun observe(): Flow<ConditionEntityLists> =
    combine(
        accounts.observeAllActive(),
        accountGroups.observeAllActive(),
        categories.observeChanges(),
        categoryGroups.observeChanges(),
        payees.observeListChanges(),
      ) { _, _, _, _, _ ->
      }
      .mapLatest { load() }

  override suspend fun load(): ConditionEntityLists {
    val activePayees = payees.getAllActive()
    return ConditionEntityLists(
      accounts = accounts.getAllActive().entities({ it.id.toString() }, { it.name }),
      accountGroups = accountGroups.getAllActive().entities({ it.id.toString() }, { it.name }),
      categories = categories.getAllActive().entities({ it.id.toString() }, { it.name }),
      categoryGroups = categoryGroups.getAllActive().entities({ it.id.toString() }, { it.name }),
      payees = activePayees.entities({ it.id.toString() }, { it.name }),
      names = buildMap {
          accounts.nameMap().forEach { (id, name) -> name?.let { put(id.toString(), it) } }
          accountGroups.nameMap().forEach { (id, name) -> name?.let { put(id.toString(), it) } }
          categories.nameMap().forEach { (id, name) -> name?.let { put(id.toString(), it) } }
          categoryGroups.nameMap().forEach { (id, name) ->
            name?.let { put(id.toString(), it) }
          }
          activePayees.forEach { row -> row.name?.let { put(row.id.toString(), it) } }
        }
          .toImmutableMap(),
    )
  }

  private inline fun <T> List<T>.entities(
    id: (T) -> String,
    name: (T) -> String?,
  ): ImmutableList<ConditionEntity> = mapNotNull { row ->
    name(row)?.let { ConditionEntity(id(row), it) }
  }
    .toImmutableList()
}
