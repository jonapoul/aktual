package aktual.detekt.rules

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression

/**
 * Flags `SnackbarHostState.showSnackbar`, which shows in tooltip colours. Use `showNoticeSnackbar`,
 * `showWarningSnackbar` or `showErrorSnackbar` from `aktual-core:ui` instead, like upstream's
 * notification types.
 */
internal class UnthemedSnackbar(config: Config) :
  Rule(
    config = config,
    description =
      "Use showNoticeSnackbar, showWarningSnackbar or showErrorSnackbar instead of showSnackbar",
  ) {

  override fun visitCallExpression(expression: KtCallExpression) {
    super.visitCallExpression(expression)
    if (expression.calleeExpression?.text == "showSnackbar") {
      report(Finding(entity = Entity.from(expression), message = description))
    }
  }
}
