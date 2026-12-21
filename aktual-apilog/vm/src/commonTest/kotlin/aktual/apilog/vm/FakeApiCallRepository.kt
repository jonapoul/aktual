package aktual.apilog.vm

import aktual.apilog.ApiCallFilter
import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallRepository
import aktual.apilog.ApiCallSummary
import aktual.apilog.EndpointStats
import aktual.apilog.RecordedApiCall
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeApiCallRepository : ApiCallRepository {
  val calls = MutableStateFlow(emptyList<ApiCallSummary>())
  val recorded = mutableMapOf<ApiCallId, RecordedApiCall>()
  var stats = emptyList<EndpointStats>()
  val statsSince = mutableListOf<Instant?>()
  var failPages = false

  override fun observeCalls(filter: ApiCallFilter): Flow<List<ApiCallSummary>> = calls.map { list ->
    list.filter { call ->
      (filter.clients.isEmpty() || call.client in filter.clients) &&
        (filter.outcomes.isEmpty() || call.outcome in filter.outcomes) &&
        call.endpoint.contains(filter.query, ignoreCase = true)
    }
  }

  override suspend fun call(id: ApiCallId): RecordedApiCall? = recorded[id]

  override suspend fun callsAfter(id: ApiCallId?, limit: Int): List<RecordedApiCall> {
    check(!failPages) { "Failed reading calls" }
    val after = id?.value ?: 0
    return recorded.values
      .asSequence()
      .sortedBy { it.id.value }
      .filter { it.id.value > after }
      .take(limit)
      .toList()
  }

  override suspend fun endpointStats(since: Instant?): List<EndpointStats> {
    statsSince += since
    return stats
  }

  override suspend fun storageSize(): Long = 0L

  override fun ownsFile(name: String): Boolean = false

  override suspend fun clear() {
    calls.update { emptyList() }
    recorded.clear()
  }
}
