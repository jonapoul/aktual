package aktual.account.vm

sealed interface NavDestination {
  data object ToBootstrap : NavDestination

  data object ToLogin : NavDestination

  data object ToAbout : NavDestination

  data object ToDemo : NavDestination
}
