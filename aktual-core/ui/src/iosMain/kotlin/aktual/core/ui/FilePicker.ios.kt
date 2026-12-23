package aktual.core.ui

import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import okio.Source

@Composable
actual fun rememberFilePicker(
  mimeTypes: ImmutableList<String>,
  extension: String,
  title: String,
  onPick: (open: () -> Source) -> Unit,
): FilePicker = error("Picking files isn't supported on iOS yet")
