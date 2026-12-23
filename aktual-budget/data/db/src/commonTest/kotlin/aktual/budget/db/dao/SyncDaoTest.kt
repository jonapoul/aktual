package aktual.budget.db.dao

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.Dashboard
import aktual.budget.db.V_schedules
import aktual.budget.db.buildDatabase
import aktual.budget.db.dao.DatabaseTables.DASHBOARD
import aktual.budget.db.dao.DatabaseTables.PAYEES
import aktual.budget.db.dao.DatabaseTables.PAYEE_LOCATIONS
import aktual.budget.db.dao.DatabaseTables.RULES
import aktual.budget.db.dao.DatabaseTables.SCHEDULES
import aktual.budget.model.BudgetId
import aktual.budget.model.LocalChange
import aktual.budget.model.MerkleOperations
import aktual.budget.model.Message
import aktual.budget.model.MessageEnvelope
import aktual.budget.model.MessageValue
import aktual.budget.model.Timestamp
import aktual.budget.model.WidgetId
import aktual.budget.model.localChange
import aktual.test.TestCoroutineContexts
import aktual.test.inMemoryDriverFactory
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.use
import app.cash.turbine.test
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.prop
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

internal class SyncDaoTest {
  @Test
  fun `Schedule fields resolve for a rule that arrives by sync`() = runSyncDaoTest { database ->
    sendMessages(schedule() + rule(conditions = CONDITIONS))

    assertThat(database.schedule()).all {
      prop(V_schedules::_account).isEqualTo(ACCOUNT)
      prop(V_schedules::_amount).isEqualTo("-2500")
      prop(V_schedules::_date).isEqualTo("2026-09-23")
    }
  }

  @Test
  fun `Schedule fields follow the conditions when the rule changes`() = runSyncDaoTest { database ->
    sendMessages(schedule() + rule(conditions = CONDITIONS))
    sendMessages(listOf(LocalChange(RULES, RULE, "conditions", REORDERED_CONDITIONS.string())))

    assertThat(database.schedule()).all {
      prop(V_schedules::_account).isEqualTo(ACCOUNT)
      prop(V_schedules::_amount).isEqualTo("-2500")
      prop(V_schedules::_date).isNull()
    }
  }

  @Test
  fun `Rebuilding fills in schedules that have no paths`() = runSyncDaoTest { database ->
    // A budget file downloaded from the server arrives without any paths
    sendMessages(schedule() + rule(conditions = CONDITIONS))
    database.schedulesJsonPathsQueries.deleteAll()
    assertThat(database.schedule()).prop(V_schedules::_account).isNull()

    rebuildScheduleJsonPaths()

    assertThat(database.schedule()).all {
      prop(V_schedules::_account).isEqualTo(ACCOUNT)
      prop(V_schedules::_amount).isEqualTo("-2500")
      prop(V_schedules::_date).isEqualTo("2026-09-23")
    }
  }

  @Test
  fun `A dashboard change from another device reaches its observers`() = runTest {
    inMemoryDriverFactory().create(BudgetId("abc-123"), server = null).use { driver ->
      val database = buildDatabase(driver)
      val sync = SyncDao(database, driver, Clock.System)
      val contexts = TestCoroutineContexts(StandardTestDispatcher(testScheduler))

      DashboardDao(database, contexts).observeAll().test {
        assertThat(awaitItem()).isEmpty()

        val widget =
          listOf(
            localChange(DASHBOARD, "w", "type", "net-worth"),
            localChange(DASHBOARD, "w", "tombstone", 0),
          )
        val envelopes = widget.mapIndexed { index, change ->
          val timestamp = Timestamp(Instant.parse("2026-11-03T12:00:00Z"), index.toLong(), NODE)
          val message = Message(change.dataset, change.row, change.column, timestamp, change.value)
          MessageEnvelope(timestamp, isEncrypted = false, content = message)
        }
        sync.applyMessages(envelopes, sync.getCurrentMerkle())

        assertThat(awaitItem()).extracting(Dashboard::id).containsExactly(WidgetId("w"))
      }
    }
  }

  @Test
  fun `A payee location from another device keeps its fractional coordinates`() = runTest {
    inMemoryDriverFactory().create(BudgetId("abc-123"), server = null).use { driver ->
      val sync = SyncDao(buildDatabase(driver), driver, Clock.System)
      val timestamp = Timestamp(Instant.parse("2026-11-03T12:00:00Z"), 0, NODE)
      val message =
        Message(
          PAYEE_LOCATIONS,
          "loc",
          "latitude",
          timestamp,
          MessageValue.decode("N:51.5074"),
        )
      val envelope = MessageEnvelope(timestamp, isEncrypted = false, content = message)

      sync.applyMessages(listOf(envelope), sync.getCurrentMerkle())

      val latitude =
        driver
          .executeQuery(
            identifier = null,
            sql = "SELECT latitude FROM payee_locations WHERE id = 'loc'",
            mapper = { cursor ->
              QueryResult.Value(if (cursor.next().value) cursor.getDouble(0) else null)
            },
            parameters = 0,
          )
          .await()
      assertThat(latitude).isEqualTo(51.5074)
      assertThat(sync.getMessagesSince(Timestamp.fromMilliseconds(millis = 0)))
        .extracting(Message::value)
        .containsExactly(MessageValue.Real(51.5074))
    }
  }

  @Test
  fun `Resetting sync drops the log and tombstoned rows`() = runTest {
    inMemoryDriverFactory().create(BudgetId("abc-123"), server = null).use { driver ->
      val sync = SyncDao(buildDatabase(driver), driver, Clock.System)
      sync.sendMessages(
        listOf(
          localChange(PAYEES, "kept", "name", "Kept"),
          localChange(PAYEES, "kept", "tombstone", 0),
          localChange(PAYEES, "deleted", "name", "Deleted"),
          localChange(PAYEES, "deleted", "tombstone", 1),
        ),
      )

      val dropped = sync.resetSync(NODE)

      assertThat(dropped).isEqualTo(0)
      assertThat(driver.strings("SELECT id FROM payees")).containsExactly("kept")
      assertThat(sync.getMessagesSince(Timestamp.fromMilliseconds(millis = 0))).isEmpty()
      assertThat(sync.getClockTimestamp())
        .isEqualTo(Timestamp.fromMilliseconds(millis = 0, node = NODE))
      assertThat(sync.getCurrentMerkle()).isEqualTo(MerkleOperations.emptyTrie())
    }
  }

  @Test
  fun `Resetting sync counts the pending messages it drops`() = runTest {
    inMemoryDriverFactory().create(BudgetId("abc-123"), server = null).use { driver ->
      val sync = SyncDao(buildDatabase(driver), driver, Clock.System)
      sync.sendMessages(listOf(localChange(PAYEES, "payee", "name", "Newer")))
      // The first is older than the log's change to the same cell, so it's stale
      driver.insertPending(row = "payee", timestamp = "1970-01-01T00:00:00.000Z-0000-$NODE")
      driver.insertPending(row = "other", timestamp = "1970-01-01T00:00:00.000Z-0000-$NODE")

      val dropped = sync.resetSync(NODE)

      assertThat(dropped).isEqualTo(1)
      assertThat(driver.strings("SELECT row FROM messages_pending")).isEmpty()
    }
  }

  private suspend fun SqlDriver.insertPending(row: String, timestamp: String) {
    execute(
        identifier = null,
        sql =
          "INSERT INTO messages_pending (dataset, row, column, timestamp, value) " +
            "VALUES ('payees', ?, 'name', ?, 'S:Old')",
        parameters = 2,
      ) {
        bindString(0, row)
        bindString(1, timestamp)
      }
      .await()
  }

  private suspend fun SqlDriver.strings(sql: String): List<String> =
    executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
          QueryResult.Value(
            buildList { while (cursor.next().value) add(requireNotNull(cursor.getString(0))) },
          )
        },
        parameters = 0,
      )
      .await()

  private fun schedule() =
    listOf(
      LocalChange(SCHEDULES, SCHEDULE, "rule", RULE.string()),
      localChange(SCHEDULES, SCHEDULE, "completed", 0),
      localChange(SCHEDULES, SCHEDULE, "tombstone", 0),
    )

  private fun rule(conditions: String) =
    listOf(
      LocalChange(RULES, RULE, "conditions", conditions.string()),
      LocalChange(RULES, RULE, "actions", ACTIONS.string()),
      localChange(RULES, RULE, "tombstone", 0),
    )

  private fun String.string() = MessageValue.String(this)

  private suspend fun BudgetDatabase.schedule(): V_schedules =
    schedulesQueries.getFromVSchedules().awaitAsOne()

  @Test
  fun `Message count follows the sync history`() = runSyncDaoTest { database ->
    val historyDao = SyncHistoryDao(database)
    assertThat(historyDao.messageCount()).isEqualTo(0L)

    sendMessages(schedule() + rule(conditions = CONDITIONS))
    assertThat(historyDao.messageCount()).isEqualTo(6L)

    resetSync(node = NODE)
    assertThat(historyDao.messageCount()).isEqualTo(0L)

    sendMessages(rule(conditions = CONDITIONS))
    assertThat(historyDao.messageCount()).isEqualTo(3L)
  }

  private fun runSyncDaoTest(action: suspend SyncDao.(BudgetDatabase) -> Unit) = runTest {
    val driver = inMemoryDriverFactory().create(BudgetId("abc-123"), server = null)
    driver.use {
      val database = buildDatabase(driver)
      SyncDao(database, driver, Clock.System).action(database)
    }
  }

  private companion object {
    const val RULE = "6e02242a-ebe0-4c7b-83e2-50a0501ded39"
    const val SCHEDULE = "a2aea0d7-00fb-4cf1-ab38-8aa7fb19ab54"
    const val ACCOUNT = "78055dbe-680f-4605-bcd5-46a67feedcec"
    const val PAYEE = "2745db0b-b454-4877-a728-3c9f2b7056e5"
    const val NODE = "93836f5283a57c87"

    const val ACTIONS = """[{"op":"link-schedule","value":"$SCHEDULE"}]"""

    const val CONDITIONS =
      """[{"op":"is","field":"description","value":"$PAYEE"},""" +
        """{"op":"is","field":"acct","value":"$ACCOUNT"},""" +
        """{"op":"isapprox","field":"date","value":"2026-09-23"},""" +
        """{"op":"isapprox","field":"amount","value":-2500}]"""

    // No usable date, and "account" wins over the "acct" before it
    const val REORDERED_CONDITIONS =
      """[{"op":"isapprox","field":"amount","value":-2500},""" +
        """{"op":"is","field":"acct","value":"other"},""" +
        """{"op":"is","field":"account","value":"$ACCOUNT"},""" +
        """{"op":"gt","field":"date","value":"2026-09-23"}]"""
  }
}
