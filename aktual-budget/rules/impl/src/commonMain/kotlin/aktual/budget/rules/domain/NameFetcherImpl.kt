package aktual.budget.rules.domain

import aktual.budget.db.dao.AccountDao
import aktual.budget.db.dao.AccountGroupDao
import aktual.budget.db.dao.CategoryDao
import aktual.budget.db.dao.CategoryGroupDao
import aktual.budget.db.dao.PayeeDao
import aktual.budget.db.dao.ScheduleDao
import aktual.budget.model.AccountGroupId
import aktual.budget.model.AccountId
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Field
import aktual.budget.model.PayeeId
import aktual.budget.model.ScheduleId
import aktual.di.BudgetScope
import dev.zacsweers.metro.ContributesBinding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray

@ContributesBinding(BudgetScope::class)
class NameFetcherImpl(
  private val accounts: AccountDao,
  private val accountGroups: AccountGroupDao,
  private val categories: CategoryDao,
  private val categoryGroups: CategoryGroupDao,
  private val payees: PayeeDao,
  private val schedules: ScheduleDao,
) : NameFetcher {
  // Make sure this stays in sync with aktual.budget.model.FieldKt.FIELDS_WITH_IDS
  override fun invoke(field: Field, id: String): Flow<String?> = flow {
    emit(
      @Suppress("ElseCaseInsteadOfExhaustiveWhen")
      when (field) {
        Acct,
        Account -> accounts.name(AccountId(id))

        AccountGroup -> accountGroups.name(AccountGroupId(id))

        Category -> categories.name(CategoryId(id))

        CategoryGroup -> categoryGroups.name(CategoryGroupId(id))

        Description,
        Payee -> payees.name(PayeeId(id))

        else -> "NOT HANDLED YET: $field - $id"
      },
    )
  }

  override fun invoke(id: ScheduleId): Flow<String?> = flow { emit(schedules.name(id)) }

  override fun invoke(field: Field, ids: List<String>): Flow<JsonArray> = flow {
    emit(
      when (field) {
        Acct,
        Account -> accounts.names(ids.map(::AccountId)).toJsonArray()

        AccountGroup -> accountGroups.names(ids.map(::AccountGroupId)).toJsonArray()

        Category -> categories.names(ids.map(::CategoryId)).toJsonArray()

        CategoryGroup -> categoryGroups.names(ids.map(::CategoryGroupId)).toJsonArray()

        Description,
        Payee -> payees.names(ids.map(::PayeeId)).toJsonArray()

        Amount,
        Date,
        Notes,
        PayeeName,
        ImportedDescription,
        ImportedPayee,
        Saved,
        Transfer,
        Parent,
        Cleared,
        Reconciled,
        Unknown -> buildJsonArray { add(JsonPrimitive("NOT HANDLED YET: $field - $ids")) }
      },
    )
  }

  private fun <T : Any> List<T>.toJsonArray(): JsonArray = buildJsonArray {
    forEach { item -> add(JsonPrimitive(item.toString())) }
  }
}
