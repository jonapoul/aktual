package aktual.core.ui

import androidx.compose.runtime.Composable

// iOS asks by itself the first time the app connects to a local address
@Composable
actual fun rememberLocalNetworkPermissionRequest(
  openSettingsIfBlocked: Boolean,
  onResult: (Boolean) -> Unit,
): () -> Unit = { onResult(true) }
