package aktual.account.ui.login

import aktual.core.model.LoginMethod

internal sealed interface LoginAction

internal value object ChangeServer : LoginAction

internal value object NavBack : LoginAction

internal value object OpenSettings : LoginAction

internal value object SignIn : LoginAction

internal value object RetryConnection : LoginAction

internal value object CancelOpenId : LoginAction

@JvmInline internal value class OpenUrl(val url: String) : LoginAction

@JvmInline internal value class EnterPassword(val password: String) : LoginAction

@JvmInline internal value class EnterApiKey(val apiKey: String) : LoginAction

@JvmInline internal value class SelectLoginMethod(val method: LoginMethod) : LoginAction
