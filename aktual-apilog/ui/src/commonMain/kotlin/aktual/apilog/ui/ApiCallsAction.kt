package aktual.apilog.ui

import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiClient
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable internal sealed interface ApiCallsAction

internal data object NavBack : ApiCallsAction

internal data object OpenSettings : ApiCallsAction

internal data object DeleteAll : ApiCallsAction

@JvmInline internal value class Search(val query: String) : ApiCallsAction

@JvmInline internal value class ToggleClient(val client: ApiClient) : ApiCallsAction

@JvmInline internal value class ToggleOutcome(val outcome: ApiCallOutcome) : ApiCallsAction
