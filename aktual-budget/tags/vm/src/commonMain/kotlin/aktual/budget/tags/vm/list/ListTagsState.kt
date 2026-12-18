package aktual.budget.tags.vm.list

import aktual.budget.model.TagSort
import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable sealed interface ListTagsState

value object Loading : ListTagsState

@JvmInline value class Failure(val cause: String?) : ListTagsState

value object Empty : ListTagsState

value class Success(
  val tags: ImmutableList<TagItem>,
  val sort: TagSort,
  val query: String = "",
) : ListTagsState
