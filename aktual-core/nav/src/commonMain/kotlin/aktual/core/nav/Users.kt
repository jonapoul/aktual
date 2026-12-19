package aktual.core.nav

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Immutable
class UsersNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.push(UsersNavRoute)
}

@Serializable value object UsersNavRoute : NavKey
