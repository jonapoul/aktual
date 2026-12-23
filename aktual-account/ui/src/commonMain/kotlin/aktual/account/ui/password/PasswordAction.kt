package aktual.account.ui.password

import aktual.core.model.Password
import kotlin.jvm.JvmInline

internal sealed interface PasswordAction

// The actions shared with setting the first password on a new server
internal sealed interface NewPasswordAction : PasswordAction

internal data object NavBack : NewPasswordAction

internal data object Submit : NewPasswordAction

internal data object SignIn : NewPasswordAction

internal data object LeaveConfirmPassword : NewPasswordAction

@JvmInline internal value class SetCurrentPassword(val value: Password) : PasswordAction

@JvmInline internal value class SetPassword1(val value: Password) : NewPasswordAction

@JvmInline internal value class SetPassword2(val value: Password) : NewPasswordAction
