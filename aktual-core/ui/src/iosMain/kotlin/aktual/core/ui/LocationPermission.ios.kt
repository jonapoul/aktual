package aktual.core.ui

import androidx.compose.runtime.Composable

// TODO: ask with CLLocationManager
@Composable
actual fun rememberLocationPermissionRequest(
  openSettingsIfBlocked: Boolean,
  onResult: (Boolean) -> Unit,
): () -> Unit = { onResult(false) }
