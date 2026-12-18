package aktual.account.ui.url

import aktual.core.model.Protocol
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface ServerUrlAction

internal value object ConfirmUrl : ServerUrlAction

internal value object TryDemo : ServerUrlAction

internal value object OpenAbout : ServerUrlAction

internal value object OpenSettings : ServerUrlAction

internal value object TrustCertificate : ServerUrlAction

internal value object DismissCertificate : ServerUrlAction

internal value object ViewCertificate : ServerUrlAction

internal value class EnterUrl(val url: String) : ServerUrlAction

internal value class SelectProtocol(val protocol: Protocol) : ServerUrlAction
