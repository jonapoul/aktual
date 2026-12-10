package aktual.account.ui.login

import aktual.core.model.LoginMethod
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.test.readme.Demo
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class ReadmeScreenshots {
  @Test
  fun login() =
    readmeScreenshot("feature_login", showBottomBar = true, colors = DarkColors) {
      LoginScaffold(
        versions = Demo.Versions,
        serverUrl = ServerUrl(protocol = Https, baseUrl = "actual.mywebsite.com"),
        serverStatus = Connected,
        enteredPassword = Password.Dummy,
        enteredApiKey = Token(""),
        isLoading = false,
        loginFailure = null,
        loginMethods = persistentListOf(LoginMethod.Password, LoginMethod.ApiKey),
        selectedLoginMethod = LoginMethod.Password,
        onAction = {},
      )
    }
}
