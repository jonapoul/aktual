package aktual.budget.list.ui

import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Upload
import aktual.core.l10n.Strings
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualFab
import aktual.core.ui.OnAction
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** Offers creating a budget or importing one. */
@Composable
internal fun AddBudgetFab(
  isVisible: Boolean,
  isExpanded: Boolean,
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) {
  var showMenu by remember { mutableStateOf(false) }
  Box(modifier = modifier) {
    AktualFab(
      text = Strings.commonAdd,
      icon = AktualIcons.Add,
      isVisible = isVisible,
      isExpanded = isExpanded,
      onClick = { showMenu = true },
    )

    AktualDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
      val createText = Strings.commonCreateBudget
      AktualDropdownMenuItem(
        text = { Text(createText) },
        onClick = {
          showMenu = false
          onAction(CreateBudget)
        },
        leadingIcon = { Icon(AktualIcons.Add, contentDescription = null) },
      )

      val importText = Strings.commonImportBudget
      AktualDropdownMenuItem(
        text = { Text(importText) },
        onClick = {
          showMenu = false
          onAction(ImportBudget)
        },
        leadingIcon = { Icon(AktualIcons.Upload, contentDescription = null) },
      )
    }
  }
}
