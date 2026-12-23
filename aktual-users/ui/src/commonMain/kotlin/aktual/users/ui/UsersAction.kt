package aktual.users.ui

import aktual.users.vm.UserItem
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable internal sealed interface UsersAction

internal data object NavBack : UsersAction

internal data object Retry : UsersAction

internal data object LearnMore : UsersAction

internal data object AddUser : UsersAction

@JvmInline internal value class Edit(val user: UserItem) : UsersAction

@JvmInline internal value class Delete(val user: UserItem) : UsersAction
