package aktual.core.ui

import aktual.core.utils.AppCloser
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

// Apple doesn't let apps close themselves
@Composable actual fun rememberAppCloser(): AppCloser = remember { AppCloser { /* no-op */ } }
