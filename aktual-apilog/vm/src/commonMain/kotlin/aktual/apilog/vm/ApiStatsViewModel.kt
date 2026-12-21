package aktual.apilog.vm

import aktual.apilog.ApiCallRepository
import aktual.apilog.EndpointStats
import aktual.core.model.bytes
import aktual.core.utils.TimeZoneProvider
import aktual.di.AppScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.datetime.toLocalDateTime

@Stable
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ApiStatsViewModel
internal constructor(
  repository: ApiCallRepository,
  private val clock: Clock,
  private val timeZones: TimeZoneProvider,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val range = MutableStateFlow(StatsRange.AllTime)
  private val sorting = MutableStateFlow(Sorting(Calls, descending = true))

  // Recalculated whenever a call is recorded or deleted, or the range changes
  private val stats =
    combine(range, repository.observeCalls()) { range, _ -> range }
      .mapLatest { range -> range to repository.endpointStats(since(range)) }

  val state: StateFlow<ApiStatsState> =
    viewModelScope.launchMolecule(Immediate) {
      val loaded by remember { stats }.collectAsState(initial = null)
      val sorting by sorting.collectAsState()
      val (range, stats) = loaded ?: return@launchMolecule Loading
      ApiStatsState.Loaded(
        endpoints = stats.map { it.toItem() }.sortedWith(sorting.comparator()).toImmutableList(),
        range = range,
        sort = sorting.sort,
        descending = sorting.descending,
      )
    }

  fun setRange(range: StatsRange) = this.range.update { range }

  // Picking the current sort again flips its direction
  fun sortBy(sort: StatsSort) = sorting.update {
    if (it.sort == sort) it.copy(descending = !it.descending) else Sorting(sort, descending = true)
  }

  private fun since(range: StatsRange): Instant? =
    when (range) {
      LastHour -> clock.now() - 1.hours
      LastDay -> clock.now() - 1.days
      AllTime -> null
    }

  private fun EndpointStats.toItem() =
    EndpointStatsItem(
      client = client,
      method = method,
      endpoint = endpoint,
      count = count,
      successRate = (count - failures).toFloat() / count,
      medianDuration = medianDuration,
      p95Duration = p95Duration,
      maxDuration = maxDuration,
      lastCalled = lastCalledAt.toLocalDateTime(timeZones.get()),
      totalBytes = totalBytes.bytes,
    )

  private data class Sorting(val sort: StatsSort, val descending: Boolean) {
    fun comparator(): Comparator<EndpointStatsItem> {
      val ascending: Comparator<EndpointStatsItem> =
        when (sort) {
          Calls -> compareBy { it.count }
          SuccessRate -> compareBy { it.successRate }
          Median -> compareBy { it.medianDuration }
          P95 -> compareBy { it.p95Duration }
          Max -> compareBy { it.maxDuration }
          LastCalled -> compareBy { it.lastCalled }
          Data -> compareBy { it.totalBytes }
        }
      // Ties keep a stable order by endpoint
      val ordered = if (descending) ascending.reversed() else ascending
      return ordered.thenBy { it.endpoint }.thenBy { it.method }.thenBy { it.client }
    }
  }
}
