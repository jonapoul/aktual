package aktual.budget.reports.vm.report

import aktual.budget.reports.vm.CategoryGroupChoice
import aktual.budget.reports.vm.ChartData
import aktual.budget.reports.vm.CustomReportConfig
import aktual.budget.reports.vm.QueryEditorData
import aktual.budget.tags.domain.TagLabel
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
sealed interface CustomReportState {
  value object Loading : CustomReportState

  value object NotFound : CustomReportState

  // The draft is null when the saved report can't be read, so it can't be edited either. It keeps
  // its changes after the editor closes, until they're reverted. The preview is null until the
  // draft's first chart loads. A new report has no name until it's first saved
  data class Loaded(
    val name: String,
    val draft: CustomReportConfig?,
    val preview: ChartData?,
    val isEditing: Boolean,
    val hasChanges: Boolean,
    val isNew: Boolean = false,
  ) : CustomReportState
}

// What the editor picks categories, tags and filters from
@Immutable
value class CustomReportEditorData(
  val query: QueryEditorData,
  val categories: ImmutableList<CategoryGroupChoice>,
  // The visible tags a split by tag can be scoped to, by name
  val tags: ImmutableList<TagLabel> = persistentListOf(),
)
