package aktual.api.model.health

import kotlinx.serialization.Serializable

@Serializable value class GetHealthResponse(val status: String = "UP")
