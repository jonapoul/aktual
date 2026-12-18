package aktual.api.model.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
value class UploadUserFileResponse(
  @SerialName("status") val status: String,
  @SerialName("groupId") val groupId: String,
)
