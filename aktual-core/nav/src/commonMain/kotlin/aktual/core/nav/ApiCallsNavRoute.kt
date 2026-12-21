package aktual.core.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// client and endpoint pre-filter the list, e.g. from the stats screen. client is an ApiClient name,
// kept as a String so this module doesn't depend on aktual-apilog
@Serializable
data class ApiCallsNavRoute(val client: String? = null, val endpoint: String? = null) : NavKey

// id is an ApiCallId, kept as a Long so this module doesn't depend on aktual-apilog
@Serializable data class ApiCallNavRoute(val id: Long) : NavKey

@Serializable data object ApiStatsNavRoute : NavKey
