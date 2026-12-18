package aktual.budget.tags.ui.list

import aktual.budget.model.TagId
import aktual.budget.model.TagSort
import aktual.budget.tags.vm.list.TagItem

internal sealed interface ListTagsAction

internal value object Retry : ListTagsAction

internal value object OpenSearch : ListTagsAction

internal value object CloseSearch : ListTagsAction

@JvmInline internal value class SetQuery(val query: String) : ListTagsAction

internal value object CreateTag : ListTagsAction

@JvmInline internal value class EditTag(val id: TagId) : ListTagsAction

@JvmInline internal value class ViewTransactions(val id: TagId) : ListTagsAction

@JvmInline internal value class DeleteTag(val id: TagId) : ListTagsAction

internal value class SetHidden(val item: TagItem, val hidden: Boolean) : ListTagsAction

@JvmInline internal value class SetShowHidden(val show: Boolean) : ListTagsAction

@JvmInline internal value class SetSort(val sort: TagSort) : ListTagsAction
