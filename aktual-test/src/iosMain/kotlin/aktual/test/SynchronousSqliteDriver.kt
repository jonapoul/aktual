package aktual.test

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_CREATE
import androidx.sqlite.driver.bundled.SQLITE_OPEN_FULLMUTEX
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READWRITE
import androidx.sqlite.execSQL
import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.db.SqlSchema
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Runs everything straight away on the calling thread, like the JDBC driver that tests use on the
 * other platforms. The app's own driver suspends, so tests can't rely on when its queries finish.
 */
internal class SynchronousSqliteDriver(path: String, schema: SqlSchema<QueryResult.Value<Unit>>) :
  SqlDriver {
  private val connection: SQLiteConnection =
    BundledSQLiteDriver()
      .open(path, SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE or SQLITE_OPEN_FULLMUTEX)
  private val listeners = MutableStateFlow(emptyMap<String, Set<Query.Listener>>())
  private val transaction = MutableStateFlow<Transaction?>(null)

  init {
    connection.execSQL("PRAGMA foreign_keys = ON")
    val version = queryLong("PRAGMA user_version")
    if (version < schema.version) {
      if (version == 0L) schema.create(this) else schema.migrate(this, version, schema.version)
      connection.execSQL("PRAGMA user_version = ${schema.version}")
    }
  }

  override fun <R> executeQuery(
    identifier: Int?,
    sql: String,
    mapper: (SqlCursor) -> QueryResult<R>,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<R> =
    connection.prepare(sql).use { statement ->
      binders?.invoke(PreparedStatement(statement))
      QueryResult.Value(mapper(Cursor(statement)).value)
    }

  override fun execute(
    identifier: Int?,
    sql: String,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<Long> {
    connection.prepare(sql).use { statement ->
      binders?.invoke(PreparedStatement(statement))
      do {
        val hasRow = statement.step()
      } while (hasRow)
    }
    return QueryResult.Value(queryLong("SELECT changes()"))
  }

  override fun newTransaction(): QueryResult<Transacter.Transaction> {
    val enclosing = transaction.value
    if (enclosing == null) connection.execSQL("BEGIN")
    val new = Transaction(enclosing)
    transaction.update { new }
    return QueryResult.Value(new)
  }

  override fun currentTransaction(): Transacter.Transaction? = transaction.value

  override fun addListener(vararg queryKeys: String, listener: Query.Listener) =
    listeners.update { all ->
      all + queryKeys.associateWith { all[it].orEmpty() + listener }
    }

  override fun removeListener(vararg queryKeys: String, listener: Query.Listener) =
    listeners.update { all ->
      all + queryKeys.associateWith { all[it].orEmpty() - listener }
    }

  override fun notifyListeners(vararg queryKeys: String) {
    val all = listeners.value
    queryKeys.flatMapTo(mutableSetOf()) { all[it].orEmpty() }.forEach { it.queryResultsChanged() }
  }

  override fun close() = connection.close()

  private fun queryLong(sql: String): Long =
    connection.prepare(sql).use { statement ->
      statement.step()
      statement.getLong(0)
    }

  private inner class Transaction(override val enclosingTransaction: Transaction?) :
    Transacter.Transaction() {
    override fun endTransaction(successful: Boolean): QueryResult<Unit> {
      if (enclosingTransaction == null) {
        connection.execSQL(if (successful) "COMMIT" else "ROLLBACK")
      }
      transaction.update { enclosingTransaction }
      return QueryResult.Unit
    }
  }

  private class Cursor(private val statement: SQLiteStatement) : SqlCursor {
    override fun next(): QueryResult<Boolean> = QueryResult.Value(statement.step())

    override fun getString(index: Int): String? = get(index, statement::getText)

    override fun getLong(index: Int): Long? = get(index, statement::getLong)

    override fun getBytes(index: Int): ByteArray? = get(index, statement::getBlob)

    override fun getDouble(index: Int): Double? = get(index, statement::getDouble)

    override fun getBoolean(index: Int): Boolean? = getLong(index)?.let { it == 1L }

    private fun <T> get(index: Int, getter: (Int) -> T): T? =
      if (statement.isNull(index)) null else getter(index)
  }

  // SQLDelight counts parameters from 0, SQLite from 1
  private class PreparedStatement(private val statement: SQLiteStatement) : SqlPreparedStatement {
    override fun bindBytes(index: Int, bytes: ByteArray?) = bind(index, bytes, statement::bindBlob)

    override fun bindLong(index: Int, long: Long?) = bind(index, long, statement::bindLong)

    override fun bindDouble(index: Int, double: Double?) =
      bind(index, double, statement::bindDouble)

    override fun bindString(index: Int, string: String?) = bind(index, string, statement::bindText)

    override fun bindBoolean(index: Int, boolean: Boolean?) =
      bindLong(index, boolean?.let { if (it) 1L else 0L })

    private fun <T : Any> bind(index: Int, value: T?, binder: (Int, T) -> Unit) =
      if (value == null) statement.bindNull(index + 1) else binder(index + 1, value)
  }
}
