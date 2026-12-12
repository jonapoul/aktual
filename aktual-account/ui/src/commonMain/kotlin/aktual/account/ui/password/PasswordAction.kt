package aktual.account.ui.password

import aktual.core.model.Password

internal sealed interface PasswordAction

internal data object NavBack : PasswordAction

internal data object Submit : PasswordAction

@JvmInline internal value class SetPasswordsVisible(val visible: Boolean) : PasswordAction

@JvmInline internal value class SetCurrentPassword(val value: Password) : PasswordAction

@JvmInline internal value class SetPassword1(val value: Password) : PasswordAction

@JvmInline internal value class SetPassword2(val value: Password) : PasswordAction
