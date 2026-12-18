package aktual.api.model.base

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable value class InfoResponse(@SerialName("build") val build: Build)

@Serializable
value class Build(
  @SerialName("name") val name: String,
  @SerialName("description") val description: String,
  @SerialName("version") val version: String,
)
