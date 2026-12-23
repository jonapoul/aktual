package aktual.users.ui

import aktual.users.vm.AccessItem
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable internal sealed interface UserAccessAction

internal data object AccessNavBack : UserAccessAction

internal data object AccessRetry : UserAccessAction

internal data object AccessLearnMore : UserAccessAction

internal data object Grant : UserAccessAction

internal data object Transfer : UserAccessAction

@JvmInline internal value class Revoke(val user: AccessItem) : UserAccessAction
