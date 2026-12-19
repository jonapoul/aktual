package aktual.users.ui

import aktual.users.vm.AccessItem
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface UserAccessAction

internal value object AccessNavBack : UserAccessAction

internal value object AccessRetry : UserAccessAction

internal value object AccessLearnMore : UserAccessAction

internal value object Grant : UserAccessAction

internal value object Transfer : UserAccessAction

@JvmInline internal value class Revoke(val user: AccessItem) : UserAccessAction
