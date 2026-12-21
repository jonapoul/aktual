package aktual.apilog.ui

import aktual.apilog.ApiCallId
import aktual.apilog.ApiCallOutcome
import aktual.apilog.ApiClient
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable internal sealed interface ApiCallsAction

internal data object NavBack : ApiCallsAction, ApiCallAction

internal data object OpenSettings : ApiCallsAction

internal data object DeleteAll : ApiCallsAction

@JvmInline internal value class Open(val id: ApiCallId) : ApiCallsAction

@JvmInline internal value class Search(val query: String) : ApiCallsAction

@JvmInline internal value class ToggleClient(val client: ApiClient) : ApiCallsAction

@JvmInline internal value class ToggleOutcome(val outcome: ApiCallOutcome) : ApiCallsAction

@Immutable internal sealed interface ApiCallAction

@JvmInline internal value class CopyText(val text: String) : ApiCallAction

internal data object ShareCall : ApiCallAction

internal data object SaveCall : ApiCallAction

internal data object RevealValues : ApiCallAction
