package aktual.core.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object ApiCallsNavRoute : NavKey

// id is an ApiCallId, kept as a Long so this module doesn't depend on aktual-apilog
@Serializable data class ApiCallNavRoute(val id: Long) : NavKey
