package aktual.budget.budgeting.vm

import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface ReorderCategoriesState {
  value object Loading : ReorderCategoriesState

  value object Failed : ReorderCategoriesState

  data class Loaded(
    // Expense groups first, then income ones
    val groups: ImmutableList<ReorderGroup>,
    val hasChanges: Boolean,
    val isSaving: Boolean,
  ) : ReorderCategoriesState
}

@Immutable
data class ReorderGroup(
  val id: CategoryGroupId,
  val name: String,
  val isIncome: Boolean,
  val isHidden: Boolean,
  val categories: ImmutableList<ReorderCategory>,
)

@Immutable value class ReorderCategory(val id: CategoryId, val name: String, val isHidden: Boolean)

sealed interface ReorderCategoriesEvent {
  value object Saved : ReorderCategoriesEvent

  value object SaveFailed : ReorderCategoriesEvent
}
