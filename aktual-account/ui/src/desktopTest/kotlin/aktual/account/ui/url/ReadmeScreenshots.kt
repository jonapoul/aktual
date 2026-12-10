package aktual.account.ui.url

import aktual.test.readme.Demo
import aktual.test.readme.readmeScreenshot
import aktual.theme.MidnightColors
import kotlin.test.Test

class ReadmeScreenshots {
  @Test
  fun serverUrl() =
    readmeScreenshot("feature_server_url", showBottomBar = true, colors = MidnightColors) {
      ServerUrlScaffold(
        url = "actual.mywebsite.com",
        protocol = Https,
        versions = Demo.Versions,
        isEnabled = true,
        isLoading = false,
        errorMessage = null,
        isErrorClickable = false,
        onAction = {},
      )
    }
}
