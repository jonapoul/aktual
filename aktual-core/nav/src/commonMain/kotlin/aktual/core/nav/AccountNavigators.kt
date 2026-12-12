package aktual.core.nav

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey

@Immutable
class LoginNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.push(LoginNavRoute())
}

@Immutable
class SignOutNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.replaceAllWithLogin()
}

/** Keeps [ServerUrlNavRoute] below login, so back from login changes the server */
fun NavStack<NavKey>.replaceAllWithLogin(route: LoginNavRoute = LoginNavRoute()) {
  replaceAll(ServerUrlNavRoute)
  push(route)
}

@Immutable
class ServerUrlNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.replaceAll(ServerUrlNavRoute)
}

/** Keeps only [ServerUrlNavRoute] below, so back doesn't go to a login screen that can't work */
@Immutable
class BootstrapNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() {
    stack.replaceAll(ServerUrlNavRoute)
    stack.push(BootstrapNavRoute)
  }
}

@Immutable
class ChangePasswordNavigator(private val stack: NavStack<NavKey>) {
  operator fun invoke() = stack.push(ChangePasswordNavRoute())
}
