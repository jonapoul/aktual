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

  override fun observeCalls(filter: ApiCallFilter): Flow<List<ApiCallSummary>> = calls.map { list ->
    list.filter { call ->
      (filter.clients.isEmpty() || call.client in filter.clients) &&
        (filter.outcomes.isEmpty() || call.outcome in filter.outcomes) &&
        call.endpoint.contains(filter.query, ignoreCase = true)
    }
  }

  override suspend fun call(id: ApiCallId): RecordedApiCall? = recorded[id]

  override suspend fun allCalls(): List<RecordedApiCall> = recorded.values.sortedBy { it.id.value }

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
