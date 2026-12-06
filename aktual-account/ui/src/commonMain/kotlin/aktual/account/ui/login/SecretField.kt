package aktual.account.ui.login

import aktual.core.icons.AktualIcons
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.PasswordTransformation
import aktual.core.ui.keyboardFocusRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

// A labelled text field for a password or key, hidden unless the user asks to see it
@Composable
internal fun SecretField(
  label: String,
  initialValue: String,
  placeholderText: String,
  isEnabled: Boolean,
  errorText: String?,
  hintText: String?,
  testTag: String,
  onValueChange: (String) -> Unit,
  onGo: () -> Unit,
  modifier: Modifier = Modifier,
  requestFocus: Boolean = true,
) {
  val keyboard = LocalSoftwareKeyboardController.current
  val textState = rememberTextFieldState(initialText = initialValue)
  val latestOnValueChange by rememberUpdatedState(onValueChange)
  var isRevealed by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(textState) {
    snapshotFlow { textState.text.toString() }.collect { value -> latestOnValueChange(value) }
  }

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(text = label, style = typography.labelLarge, color = colors.pageTextLight)

    val focusModifier =
      if (requestFocus) Modifier.focusRequester(keyboardFocusRequester(keyboard)) else Modifier

    AktualTextField(
      modifier = Modifier.testTag(testTag).fillMaxWidth().then(focusModifier),
      state = textState,
      isEnabled = isEnabled,
      singleLine = true,
      placeholderText = placeholderText,
      outputTransformation = if (isRevealed) null else PasswordTransformation,
      keyboardOptions =
        KeyboardOptions(
          autoCorrectEnabled = false,
          capitalization = None,
          keyboardType = Password,
          imeAction = Go,
        ),
      onKeyboardAction = { _ ->
        keyboard?.hide()
        onGo()
      },
      trailingIcon = {
        AktualIconButton(
          imageVector = if (isRevealed) AktualIcons.ViewHide else AktualIcons.ViewShow,
          contentDescription =
            if (isRevealed) Strings.commonHidePassword else Strings.commonShowPassword,
          onClick = { isRevealed = !isRevealed },
        )
      },
      isError = errorText != null,
    )

    if (errorText != null) {
      Text(
        modifier = Modifier.testTag(Tags.LoginFailureText),
        text = errorText,
        style = typography.bodySmall,
        color = colors.errorText,
      )
    }

    if (hintText != null) {
      Text(text = hintText, style = typography.bodySmall, color = colors.pageTextLight)
    }
  }
}
