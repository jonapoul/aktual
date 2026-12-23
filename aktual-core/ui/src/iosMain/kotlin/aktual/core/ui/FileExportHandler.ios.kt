package aktual.core.ui

import androidx.compose.runtime.Composable

@Composable
actual fun rememberFileExportHandler(mimeType: String, saveTitle: String): FileExportHandler =
  error("Exporting files isn't supported on iOS yet")
