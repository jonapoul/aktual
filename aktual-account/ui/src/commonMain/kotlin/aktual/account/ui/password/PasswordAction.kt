package aktual.account.ui.password

import aktual.core.model.Password

internal sealed interface PasswordAction

// The actions shared with setting the first password on a new server
internal sealed interface NewPasswordAction : PasswordAction

internal value object NavBack : NewPasswordAction

internal value object Submit : NewPasswordAction

internal value object SignIn : NewPasswordAction

internal value object LeaveConfirmPassword : NewPasswordAction

@JvmInline internal value class SetCurrentPassword(val value: Password) : PasswordAction

@JvmInline internal value class SetPassword1(val value: Password) : NewPasswordAction

@JvmInline internal value class SetPassword2(val value: Password) : NewPasswordAction
