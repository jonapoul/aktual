package aktual.api.model.sync

import aktual.budget.model.BudgetId
import aktual.core.model.Token
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
value class GetUserKeyRequest(
  @SerialName("fileId") val id: BudgetId,
  @SerialName("token") val token: Token,
)
