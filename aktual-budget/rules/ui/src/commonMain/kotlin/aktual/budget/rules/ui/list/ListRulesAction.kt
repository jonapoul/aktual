package aktual.budget.rules.ui.list

import aktual.budget.model.RuleId
import kotlin.jvm.JvmInline

internal sealed interface ListRulesAction

internal data object Retry : ListRulesAction

internal data object CreateNew : ListRulesAction

internal data object OpenSearch : ListRulesAction

internal data object CloseSearch : ListRulesAction

internal data object ClearPayee : ListRulesAction

@JvmInline internal value class SetQuery(val query: String) : ListRulesAction

@JvmInline internal value class Delete(val id: RuleId) : ListRulesAction

@JvmInline internal value class Edit(val id: RuleId) : ListRulesAction

@JvmInline internal value class OpenUrl(val url: String) : ListRulesAction
