package aktual.core.ui

import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * A wrapper around [BasicAlertDialog] that signals [DialogBlurState] so the background blur overlay
 * animates in while this dialog is showing.
 */
@Composable
fun AktualAlertDialog(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  properties: DialogProperties = DialogProperties(),
  content: @Composable () -> Unit,
) {
  val dialogBlurState = LocalDialogBlurState.current
  DisposableEffect(Unit) {
    dialogBlurState.activeDialogCount++
    onDispose { dialogBlurState.activeDialogCount-- }
  }

  BasicAlertDialog(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    properties = properties,
    content = content,
  )
}

@Composable
fun AktualAlertDialog(
  title: String?,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  buttons: (@Composable RowScope.() -> Unit)? = null,
  icon: ImageVector? = null,
  highlight: Color? = null,
  properties: DialogProperties = DialogProperties(),
  content: @Composable ColumnScope.() -> Unit,
) {
  AktualAlertDialog(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    properties = properties,
  ) {
    AktualAlertDialogContent(
      title = title,
      buttons = buttons,
      icon = icon,
      highlight = highlight,
      content = content,
    )
  }
}

@Composable
fun AktualAlertDialogContent(
  title: String?,
  buttons: (@Composable RowScope.() -> Unit)?,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  highlight: Color? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.border(Hairline, highlight ?: colors.modalBorder, DialogShape),
    shape = DialogShape,
    color = colors.modalBackground,
    tonalElevation = AlertDialogDefaults.TonalElevation,
  ) {
    Column(
      modifier =
        Modifier.defaultMinSize(minWidth = MinWidth)
          .background(colors.modalBackground)
          .padding(Dimens.VeryLarge),
      horizontalAlignment = CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(Dimens.Large, alignment = Alignment.Top),
    ) {
      Row(
        verticalAlignment = CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
      ) {
        if (icon != null) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = highlight ?: colors.accentText,
          )
        }

        if (title != null) {
          Text(
            modifier = Modifier.padding(vertical = Dimens.Large),
            text = title,
            color = highlight ?: colors.accentText,
            style = typography.headlineSmall,
            textAlign = Center,
          )
        }
      }

      CompositionLocalProvider(
        LocalContentColor provides colors.text,
        LocalSurfaceColor provides colors.modalBackground,
      ) {
        ProvideTextStyle(typography.bodyMedium) {
          // Only the content scrolls, so the title and buttons stay on screen in a short window
          Column(
            modifier =
              Modifier.weight(1f, fill = false)
                .widthIn(min = MinWidth - Dimens.VeryLarge * 2)
                .verticalScrollWithBar(),
            horizontalAlignment = CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.Large),
            content = content,
          )
        }
      }

      if (buttons != null) {
        CompositionLocalProvider(LocalContentColor provides colors.accentText) {
          FlowRow(
            modifier = Modifier.align(Alignment.End),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Large, Alignment.End),
            content = buttons,
          )
        }
      }
    }
  }
}

private val MinWidth = 300.dp

@Preview
@Composable
private fun PreviewExampleContentWithButtons(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    AktualAlertDialogContent(
      modifier = Modifier.padding(4.dp),
      title = "Hello world",
      buttons = {
        DialogTextButton(kind = Destructive, text = "Delete", onClick = {})
        DialogTextButton(text = "Dismiss", onClick = {})
      },
      content = {
        Text(
          "This is some text with even more text here to show how it behaves when splitting over lines",
        )
        AktualButton(kind = Primary, text = "Button A", onClick = {})
        Text("This is some text")
        AktualButton(text = "Button B", onClick = {})
      },
    )
  }

@Preview
@Composable
private fun PreviewExampleContentWithoutButtons(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    AktualAlertDialogContent(
      modifier = Modifier.padding(4.dp),
      title = "Hello world",
      buttons = null,
      highlight = colors.noticeText,
      content = {
        Column(horizontalAlignment = CenterHorizontally) {
          Text("First paragraph")
          AktualButton(kind = Primary, text = "Button C", onClick = {})
          Text("Second paragraph")
          AktualButton(text = "Button D", onClick = {})
        }
      },
    )
  }
