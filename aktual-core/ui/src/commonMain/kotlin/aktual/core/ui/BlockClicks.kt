package aktual.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

// An empty pointer input stops clicks reaching the content underneath. Clicks on the children and
// scrolling still work
fun Modifier.blockClicks(): Modifier = pointerInput(Unit) {}
