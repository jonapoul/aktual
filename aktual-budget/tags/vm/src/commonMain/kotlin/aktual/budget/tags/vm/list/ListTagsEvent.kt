package aktual.budget.tags.vm.list

import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable
sealed interface ListTagsEvent {
  @JvmInline value class Deleted(val item: TagItem) : ListTagsEvent

  @JvmInline value class DeleteFailed(val tag: String?) : ListTagsEvent

  @JvmInline value class RestoreFailed(val tag: String) : ListTagsEvent

  @JvmInline value class Hidden(val item: TagItem) : ListTagsEvent

  @JvmInline value class VisibilityFailed(val tag: String) : ListTagsEvent
}
