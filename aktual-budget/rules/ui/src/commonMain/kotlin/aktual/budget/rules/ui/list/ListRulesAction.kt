package aktual.budget.rules.ui.list

import aktual.budget.model.RuleId

internal sealed interface ListRulesAction

internal value object Retry : ListRulesAction

internal value object CreateNew : ListRulesAction

internal value object OpenSearch : ListRulesAction

internal value object CloseSearch : ListRulesAction

internal value object ClearPayee : ListRulesAction

@JvmInline internal value class SetQuery(val query: String) : ListRulesAction

@JvmInline internal value class Delete(val id: RuleId) : ListRulesAction

@JvmInline internal value class Edit(val id: RuleId) : ListRulesAction

@JvmInline internal value class OpenUrl(val url: String) : ListRulesAction
