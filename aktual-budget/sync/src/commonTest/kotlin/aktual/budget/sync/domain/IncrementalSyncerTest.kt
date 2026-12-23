package aktual.budget.sync.domain

import aktual.api.client.SyncRejectedException
import aktual.budget.db.dao.SyncDao
import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.model.Merkle
import aktual.budget.model.MerkleOperations
import aktual.budget.model.Message
import aktual.budget.model.MessageEnvelope
import aktual.budget.model.MessageValue
import aktual.budget.model.SyncResponse
import aktual.budget.model.Timestamp
import aktual.budget.proto.SyncRequestEncoder
import aktual.budget.utils.BudgetLocalPreferences
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import okio.ByteString.Companion.encodeUtf8

class IncrementalSyncerTest {
  private val requests = mutableListOf<Request>()
  private val responses = ArrayDeque<List<MessageEnvelope>>()
  private val syncApi = TestBudgetSyncApi()

  private val encoder = SyncRequestEncoder { _, _, since, messages ->
    requests += Request(since, messages)
    "request-${requests.size}".encodeUtf8()
  }

  @Test
  fun `Sends a large backlog to the server in batches`() = runSyncDaoTest { dao, _ ->
    val bigValue = MessageValue.String("x".repeat(BIG_MESSAGE_BYTES))
    val local = List(6) { i -> message("note-$i", bigValue, timestamp(minute = 20 + i)) }
    val other = message("other", MessageValue.Number(100), timestamp(minute = 0))
    val later = message("later", MessageValue.Number(200), timestamp(minute = 30))
    responses.addAll(
      listOf(listOf(envelope(other)), emptyList(), listOf(envelope(later), envelope(other))),
    )

    // Matches the local one once every message is applied, so the sync doesn't retry
    val merkle =
      (local + other + later).fold(MerkleOperations.emptyTrie()) { trie, message ->
        MerkleOperations.insert(trie, message.timestamp)
      }
    syncApi.onSync = { SyncResponse(responses.removeFirst(), Merkle(merkle.toString())) }
    dao.applyMessages(
      envelopes = local.map(::envelope),
      currentMerkle = dao.getCurrentMerkle(),
      updatedClockTimestamp = CLOCK,
    )

    val result = syncer(dao).sync()

    assertThat(requests.map { it.messages.size }).containsExactly(2, 2, 2)
    assertThat(requests)
      .extracting(IncrementalSyncerTest.Request::since)
      .containsExactly(SINCE, CLOCK, CLOCK)
    assertThat(requests.flatMap { it.messages }).isEqualTo(local)
    assertThat(responses).isEmpty()
    assertThat(dao.getMessagesSince(EPOCH)).isEqualTo(listOf(other) + local + later)
    assertThat(result).isEqualTo(SyncResult.Success(affectedTables = setOf("notes")))
  }

  @Test
  fun `Budget deleted from the server`() = runSyncDaoTest { dao, _ ->
    syncApi.onSync = { throw SyncRejectedException(FileNotFound) }

    assertThat(syncer(dao).sync()).isEqualTo(FileNotFoundError)
  }

  @Test
  fun `Still sends one request with nothing to upload`() {
    assertThat(splitIntoSyncBatches(emptyList())).containsExactly(emptyList<Message>())
  }

  @Test
  fun `Oversized message gets a batch of its own`() {
    val small = message("small", MessageValue.Number(1), timestamp(minute = 0))
    val huge = message("huge", MessageValue.String("x".repeat(500)), timestamp(minute = 1))

    val batches = splitIntoSyncBatches(listOf(small, huge, small), maxBytes = 300)

    assertThat(batches).containsExactly(listOf(small), listOf(huge), listOf(small))
  }

  @Test
  fun `Batches stay under the size limit`() {
    val value = MessageValue.String("x".repeat(1000))
    val messages = List(100) { i -> message("row-$i", value, timestamp(minute = i)) }

    val batches = splitIntoSyncBatches(messages, maxBytes = 10_000)

    // Each message is ~1.1KB once the overhead is added, so 8 fit under the limit
    assertThat(batches).extracting { it.size }.isEqualTo(List(12) { 8 } + 4)
    assertThat(batches.flatten()).isEqualTo(messages)
  }

  private fun syncer(syncDao: SyncDao) =
    IncrementalSyncerImpl(
      syncApi = syncApi,
      encoder = encoder,
      budgetMetadata =
        TestMetadata(
          DbMetadata(groupId = "group", cloudFileId = BudgetId("abc"), lastSyncedTimestamp = SINCE),
        ),
      clock = Clock.System,
      syncDao = syncDao,
    )

  private data class Request(val since: Timestamp, val messages: List<Message>)

  @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
  private class TestMetadata(initial: DbMetadata) :
    BudgetLocalPreferences, MutableStateFlow<DbMetadata> by MutableStateFlow(initial)

  private companion object {
    const val BIG_MESSAGE_BYTES = 1_572_864 // 1.5MB, so two fit in a 4MB batch but three don't
    val EPOCH = Timestamp.fromMilliseconds(0)
    val SINCE = timestamp(minute = 10)
    val CLOCK = timestamp(minute = 26)

    fun timestamp(minute: Int) = Timestamp.fromMilliseconds(1_700_000_000_000L + minute * 60_000L)

    fun message(row: String, value: MessageValue, timestamp: Timestamp) =
      Message(dataset = "notes", row = row, column = "note", timestamp = timestamp, value = value)

    fun envelope(message: Message) =
      MessageEnvelope(timestamp = message.timestamp, isEncrypted = false, content = message)
  }
}
