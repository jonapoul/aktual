package aktual.core.nav

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey

@Immutable
class ApiCallsNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.push(ApiCallsNavRoute)
}

@Immutable
class ApiCallNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke(id: Long) = stack.push(ApiCallNavRoute(id))
}
