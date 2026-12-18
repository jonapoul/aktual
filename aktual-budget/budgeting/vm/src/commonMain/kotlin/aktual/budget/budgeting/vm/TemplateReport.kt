package aktual.budget.budgeting.vm

import aktual.budget.budgeting.domain.CategoryError
import aktual.budget.budgeting.domain.PastTarget
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlinx.collections.immutable.ImmutableList

// What applying or checking templates found, shown until dismissed
@Immutable
sealed interface TemplateReport {
  // Nothing was budgeted
  @JvmInline value class Errors(val errors: ImmutableList<CategoryError>) : TemplateReport

  @JvmInline value class PastTargets(val targets: ImmutableList<PastTarget>) : TemplateReport
}
