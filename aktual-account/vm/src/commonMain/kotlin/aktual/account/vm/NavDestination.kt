package aktual.account.vm

sealed interface NavDestination {
  value object ToBootstrap : NavDestination

  value object ToLogin : NavDestination

  value object ToAbout : NavDestination

  value object ToDemo : NavDestination
}
