package aktual.core.model

/** How to reach the actions on a row of a list, like deleting it. */
enum class RowActions {
  Swipe,
  Menu;

  companion object {
    val Default: RowActions
      get() = PlatformRowActions
  }
}

internal expect val PlatformRowActions: RowActions
