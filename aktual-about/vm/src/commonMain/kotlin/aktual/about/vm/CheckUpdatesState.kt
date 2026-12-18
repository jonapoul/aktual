package aktual.about.vm

import kotlinx.serialization.Serializable

@Serializable
sealed interface CheckUpdatesState {
  @Serializable value object Inactive : CheckUpdatesState

  @Serializable value object Checking : CheckUpdatesState

  @Serializable value object NoUpdateFound : CheckUpdatesState

  @Serializable value class Failed(val cause: String) : CheckUpdatesState

  @Serializable value class UpdateFound(val version: String, val url: String) : CheckUpdatesState
}
