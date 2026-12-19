package aktual.core.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface BudgetServer {
  data class Remote(val url: ServerUrl, val token: Token) : BudgetServer

  value object None : BudgetServer
}

val BudgetServer.isApiKeySession: Boolean
  get() = this is Remote && token.isApiKey

val BudgetServer.urlOrNull: ServerUrl?
  get() = (this as? Remote)?.url
