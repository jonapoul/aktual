package aktual.about.vm

import kotlinx.serialization.Serializable

@Serializable
sealed interface CheckUpdatesState {
  @Serializable data object Inactive : CheckUpdatesState

  @Serializable data object Checking : CheckUpdatesState

  @Serializable data object NoUpdateFound : CheckUpdatesState

  @Serializable value class Failed(val cause: String) : CheckUpdatesState

  @Serializable value class UpdateFound(val version: String, val url: String) : CheckUpdatesState
}
