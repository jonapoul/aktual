package aktual.detekt.rules

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtImportDirective

/**
 * Flags imports of Material3 composables that `aktual-core:ui` wraps, so features use the `Aktual*`
 * versions. core:ui itself is excluded in the rule's config.
 */
internal class WrappedMaterialImport(config: Config) :
  Rule(
    config = config,
    description = "Use the aktual.core.ui wrapper instead of the Material3 composable",
  ) {

  override fun visitImportDirective(importDirective: KtImportDirective) {
    super.visitImportDirective(importDirective)
    val fqName = importDirective.importedFqName
    if (fqName == null || fqName.parent().asString() != MATERIAL3) {
      return
    }

    val replacement = REPLACEMENTS[fqName.shortName().asString()]
    if (replacement != null) {
      report(
        Finding(
          entity = Entity.from(importDirective),
          message = "Use $replacement instead of $fqName",
        ),
      )
    }
  }

  private companion object {
    const val MATERIAL3 = "androidx.compose.material3"

    @Suppress("StringLiteralDuplication")
    val REPLACEMENTS =
      mapOf(
        "AlertDialog" to "AktualAlertDialog",
        "BasicAlertDialog" to "AktualAlertDialog",
        "Button" to "AktualButton",
        "ElevatedButton" to "AktualButton",
        "FilledTonalButton" to "AktualButton",
        "OutlinedButton" to "AktualButton",
        "TextButton" to "AktualButton",
        "FilledIconButton" to "AktualIconButton",
        "FilledTonalIconButton" to "AktualIconButton",
        "IconButton" to "AktualIconButton",
        "OutlinedIconButton" to "AktualIconButton",
        "ExtendedFloatingActionButton" to "AktualFab",
        "FloatingActionButton" to "AktualFab",
        "LargeFloatingActionButton" to "AktualFab",
        "SmallFloatingActionButton" to "AktualFab",
        "DatePickerDialog" to "AktualDatePickerDialog",
        "DropdownMenu" to "AktualDropdownMenu",
        "DropdownMenuItem" to "AktualDropdownMenuItem",
        "CheckableDropdownMenuItem" to "AktualCheckableDropdownMenuItem",
        "SelectableDropdownMenuItem" to "AktualSelectableDropdownMenuItem",
        "ExposedDropdownMenuBox" to "AktualExposedDropDownMenu",
        "ModalBottomSheet" to "AktualModalBottomSheet",
        "CircularProgressIndicator" to "AktualProgressIndicator",
        "Snackbar" to "AktualSnackbarHost",
        "SnackbarHost" to "AktualSnackbarHost",
        "OutlinedTextField" to "AktualTextField",
        "TextField" to "AktualTextField",
        "CenterAlignedTopAppBar" to "AktualTopAppBar",
        "TopAppBar" to "AktualTopAppBar",
      )
  }
}
