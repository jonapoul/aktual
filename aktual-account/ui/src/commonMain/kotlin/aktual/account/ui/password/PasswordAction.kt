package aktual.account.ui.password

import aktual.core.model.Password

internal sealed interface PasswordAction

internal data object NavBack : PasswordAction

internal data object Submit : PasswordAction

internal data object SignIn : PasswordAction

internal data object LeaveConfirmPassword : PasswordAction

@JvmInline internal value class SetCurrentPassword(val value: Password) : PasswordAction

@JvmInline internal value class SetPassword1(val value: Password) : PasswordAction

@JvmInline internal value class SetPassword2(val value: Password) : PasswordAction
