package aktual.account.ui.login

import aktual.core.icons.AktualIcons
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.PasswordTransformation
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.keyboardFocusRequester
import aktual.theme.Colors
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.Top
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

// A labelled text field for a password or key, hidden unless the user asks to see it
@Composable
internal fun SecretField(
  label: String,
  initialValue: String,
  placeholderText: String?,
  isEnabled: Boolean,
  errorText: String?,
  hintText: String?,
  testTag: String,
  onValueChange: (String) -> Unit,
  onGo: () -> Unit,
  modifier: Modifier = Modifier,
  requestFocus: Boolean = true,
  focusRequester: FocusRequester? = null,
  imeAction: ImeAction = Go,
) {
  val keyboard = LocalSoftwareKeyboardController.current
  val textState = rememberTextFieldState(initialText = initialValue)
  val latestOnValueChange by rememberUpdatedState(onValueChange)
  var isRevealed by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(textState) {
    snapshotFlow { textState.text.toString() }.collect { value -> latestOnValueChange(value) }
  }

  Column(modifier = modifier) {
    Text(text = label, style = typography.labelLarge, color = colors.pageTextLight)

    val requester = if (requestFocus) keyboardFocusRequester(keyboard) else focusRequester
    val focusModifier = if (requester != null) Modifier.focusRequester(requester) else Modifier

    AktualTextField(
      modifier =
        Modifier.padding(top = Dimens.Large).testTag(testTag).fillMaxWidth().then(focusModifier),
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
          imeAction = imeAction,
        ),
      onKeyboardAction = { _ ->
        if (imeAction == Go) keyboard?.hide()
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

    ExpandingText(
      text = errorText,
      color = colors.errorText,
      modifier = Modifier.testTag(Tags.LoginFailureText),
    )

    ExpandingText(text = hintText, color = colors.pageTextLight)
  }
}

@Composable
private fun ExpandingText(text: String?, color: Color, modifier: Modifier = Modifier) {
  CapturedAnimatedVisibility(
    visible = text != null,
    enter = fadeIn() + expandVertically(expandFrom = Top),
    exit = fadeOut() + shrinkVertically(shrinkTowards = Top),
  ) {
    text?.let { shown ->
      Text(
        modifier = modifier.padding(top = Dimens.Medium),
        text = shown,
        style = typography.bodySmall,
        color = color,
      )
    }
  }
}

@Preview
@Composable
private fun PreviewSecretField(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    var showError by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
      SecretField(
        label = Strings.loginPasswordLabel,
        initialValue = "hunter2",
        placeholderText = Strings.loginPasswordLabel,
        isEnabled = true,
        errorText = if (showError) Strings.loginFailurePassword else null,
        hintText = if (showHint) Strings.loginPasswordForgot else null,
        testTag = "",
        onValueChange = {},
        onGo = {},
        requestFocus = false,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Large)) {
        AktualButton(text = "Toggle error", onClick = { showError = !showError })
        AktualButton(text = "Toggle hint", onClick = { showHint = !showHint })
      }
    }
  }
