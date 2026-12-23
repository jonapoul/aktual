package aktual.core.openid

import aktual.core.model.Token
import aktual.core.utils.OpenIdRedirects
import aktual.core.utils.OpenIdRedirects.Companion.HOST
import aktual.core.utils.OpenIdRedirects.Companion.PATH
import aktual.core.utils.OpenIdRedirects.Companion.TOKEN
import aktual.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.CONFLATED
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import platform.Foundation.NSURLComponents
import platform.Foundation.NSURLQueryItem

// Info.plist routes this scheme back to the app, which passes it here. See AndroidOpenIdRedirects
// for why it's the official app's scheme
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class IosOpenIdRedirects internal constructor() : OpenIdRedirects {
  private val received = Channel<Token>(CONFLATED)

  override val tokens: Flow<Token> = received.receiveAsFlow()

  override suspend fun returnUrl(): String = "$SCHEME://$HOST"

  // Returns false if the URL wasn't a sign-in redirect
  fun onUrl(url: String): Boolean {
    val components = NSURLComponents.componentsWithString(url) ?: return false
    if (components.scheme != SCHEME || components.host != HOST || components.path != PATH) {
      return false
    }
    val token =
      components.queryItems
        .orEmpty()
        .filterIsInstance<NSURLQueryItem>()
        .firstOrNull { it.name == TOKEN }
        ?.value
        ?.takeIf { it.isNotEmpty() } ?: return false
    received.trySend(Token(token))
    return true
  }

  private companion object {
    const val SCHEME = "actualbudget"
  }
}
