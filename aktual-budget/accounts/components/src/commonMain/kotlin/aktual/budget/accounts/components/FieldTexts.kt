package aktual.budget.accounts.components

import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
  Text(
    modifier = modifier.padding(bottom = 4.dp),
    text = text,
    style = typography.labelLarge,
    color = colors.textTertiary,
  )
}

@Composable
fun ErrorText(text: String, modifier: Modifier = Modifier) {
  Text(modifier = modifier, text = text, style = typography.bodyMedium, color = colors.errorText)
}
