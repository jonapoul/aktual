package aktual.account.ui.url

import aktual.core.model.Protocol
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface ServerUrlAction

internal data object ConfirmUrl : ServerUrlAction

internal data object TryDemo : ServerUrlAction

internal data object OpenAbout : ServerUrlAction

internal data object OpenSettings : ServerUrlAction

internal data object TrustCertificate : ServerUrlAction

internal data object DismissCertificate : ServerUrlAction

internal data object ViewCertificate : ServerUrlAction

internal value class EnterUrl(val url: String) : ServerUrlAction

internal value class SelectProtocol(val protocol: Protocol) : ServerUrlAction
