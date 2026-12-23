package aktual.account.vm

import aktual.core.model.Token
import aktual.core.utils.OpenIdRedirects
import kotlinx.coroutines.flow.emptyFlow

internal object FakeOpenIdRedirects : OpenIdRedirects {
  override val tokens = emptyFlow<Token>()

  override suspend fun returnUrl() = "aktual.test://localhost"
}
