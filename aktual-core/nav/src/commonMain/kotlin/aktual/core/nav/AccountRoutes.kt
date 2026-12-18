package aktual.core.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// sessionEnded shows a dialog explaining the server ended the session, e.g. an expired token
@Serializable value class LoginNavRoute(val sessionEnded: Boolean = false) : NavKey

@Serializable data object ServerUrlNavRoute : NavKey

@Serializable data object BootstrapNavRoute : NavKey

// closesBudget warns that the open budget will close, when coming from inside one
@Serializable value class ChangePasswordNavRoute(val closesBudget: Boolean = false) : NavKey
