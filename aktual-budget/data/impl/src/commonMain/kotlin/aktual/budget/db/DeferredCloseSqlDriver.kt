package aktual.budget.db

import app.cash.sqldelight.SuspendingTransacter.TransactionDispatcher
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withContext

/**
 * Closing the androidx driver finalizes cached statements on connections that other threads may
 * still be using, which crashes in native code. This rejects new calls once closed, and only closes
 * [delegate] when the last call in flight finishes. Transactions already in flight can still
 * finish.
 */
internal class DeferredCloseSqlDriver(private val delegate: SqlDriver) :
  SqlDriver by delegate, TransactionDispatcher {
  // Only used for its atomic updates, since common code has no lock
  private val state = MutableStateFlow(State())

  override fun <R> executeQuery(
    identifier: Int?,
    sql: String,
    mapper: (SqlCursor) -> QueryResult<R>,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<R> = QueryResult.AsyncValue {
    guard { delegate.executeQuery(identifier, sql, mapper, parameters, binders).await() }
  }

  override fun execute(
    identifier: Int?,
    sql: String,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<Long> = QueryResult.AsyncValue {
    guard { delegate.execute(identifier, sql, parameters, binders).await() }
  }

  override fun newTransaction(): QueryResult<Transacter.Transaction> = QueryResult.AsyncValue {
    guard { delegate.newTransaction().await() }
  }

  override suspend fun <R> dispatch(transaction: suspend () -> R): R = guard {
    withContext(InTransaction()) {
      if (delegate is TransactionDispatcher) delegate.dispatch(transaction) else transaction()
    }
  }

  override fun close() {
    val before = state.getAndUpdate { it.copy(closed = true) }
    if (!before.closed && before.inFlight == 0) delegate.close()
  }

  private suspend fun <T> guard(block: suspend () -> T): T {
    val inTransaction = currentCoroutineContext()[InTransaction] != null
    state.update { current ->
      check(!current.closed || inTransaction) { "Database is closed" }
      current.copy(inFlight = current.inFlight + 1)
    }
    try {
      return block()
    } finally {
      val after = state.updateAndGet { it.copy(inFlight = it.inFlight - 1) }
      if (after.closed && after.inFlight == 0) delegate.close()
    }
  }

  private data class State(val inFlight: Int = 0, val closed: Boolean = false)

  private class InTransaction : AbstractCoroutineContextElement(InTransaction) {
    companion object Key : CoroutineContext.Key<InTransaction>
  }
}
