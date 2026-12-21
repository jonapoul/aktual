package aktual.core.nav

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey

@Immutable
class ApiCallsNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.push(ApiCallsNavRoute())

  operator fun invoke(client: String, endpoint: String) =
    stack.push(ApiCallsNavRoute(client, endpoint))
}

@Immutable
class ApiCallNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke(id: Long) = stack.push(ApiCallNavRoute(id))
}

@Immutable
class ApiStatsNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.push(ApiStatsNavRoute)
}
