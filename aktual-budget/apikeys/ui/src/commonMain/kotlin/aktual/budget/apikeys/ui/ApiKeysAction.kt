package aktual.budget.apikeys.ui

import aktual.budget.apikeys.vm.ApiKeyItem
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface ApiKeysAction

internal value object NavBack : ApiKeysAction

internal value object Retry : ApiKeysAction

internal value object NewKey : ApiKeysAction

@JvmInline internal value class Revoke(val key: ApiKeyItem) : ApiKeysAction
