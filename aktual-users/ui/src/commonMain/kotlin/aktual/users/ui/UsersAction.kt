package aktual.users.ui

import aktual.users.vm.UserItem
import androidx.compose.runtime.Immutable

@Immutable internal sealed interface UsersAction

internal value object NavBack : UsersAction

internal value object Retry : UsersAction

internal value object LearnMore : UsersAction

internal value object AddUser : UsersAction

@JvmInline internal value class Edit(val user: UserItem) : UsersAction

@JvmInline internal value class Delete(val user: UserItem) : UsersAction
