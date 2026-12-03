package aktual.users.ui

import androidx.compose.runtime.Immutable

@Immutable internal sealed interface UsersAction

internal data object NavBack : UsersAction

internal data object Retry : UsersAction

internal data object LearnMore : UsersAction
