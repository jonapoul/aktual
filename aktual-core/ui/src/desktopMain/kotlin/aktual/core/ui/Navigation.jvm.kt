package aktual.core.ui

import aktual.core.utils.AppCloser
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberAppCloser(): AppCloser = remember { AppCloser { /* no-op. TODO: implement? */ } }
