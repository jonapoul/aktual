package aktual.apilog.ui

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiClient
import aktual.apilog.vm.StatsRange
import aktual.apilog.vm.StatsSort
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable internal sealed interface ApiCallsAction

internal data object NavBack : ApiCallsAction, ApiCallAction, ApiStatsAction

internal data object OpenSettings : ApiCallsAction

internal data object OpenStats : ApiCallsAction

internal data object ShareAll : ApiCallsAction

internal data object SaveAll : ApiCallsAction

internal data object DeleteAll : ApiCallsAction

@JvmInline internal value class Open(val id: ApiCallId) : ApiCallsAction

internal data object OpenSearch : ApiCallsAction

internal data object CloseSearch : ApiCallsAction

@JvmInline internal value class Search(val query: String) : ApiCallsAction

@JvmInline internal value class ToggleClient(val client: ApiClient) : ApiCallsAction

@JvmInline internal value class ToggleOutcome(val outcome: ApiCallOutcome) : ApiCallsAction

@Immutable internal sealed interface ApiCallAction

@JvmInline internal value class CopyText(val text: String) : ApiCallAction

internal data object ShareCall : ApiCallAction

internal data object SaveCall : ApiCallAction

internal data object RevealValues : ApiCallAction

@Immutable internal sealed interface ApiStatsAction

@JvmInline internal value class SetRange(val range: StatsRange) : ApiStatsAction

@JvmInline internal value class SortBy(val sort: StatsSort) : ApiStatsAction

internal data class OpenEndpoint(val client: ApiClient, val endpoint: String) : ApiStatsAction
