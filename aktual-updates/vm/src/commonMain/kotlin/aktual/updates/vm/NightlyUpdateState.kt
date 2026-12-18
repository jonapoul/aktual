package aktual.updates.vm

import androidx.compose.runtime.Immutable

@Immutable
sealed interface NightlyUpdateState {
  data object None : NightlyUpdateState

  value class Available(
    val installed: Version,
    val nightly: Version,
    val commitsAhead: Int,
    val apkUrl: String,
  ) : NightlyUpdateState
}

@Immutable value class Version(val name: String, val gitHash: String)
