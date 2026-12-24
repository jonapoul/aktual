package aktual.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.collections.immutable.ImmutableList
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.Source
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeData
import platform.darwin.NSObject

@Composable
actual fun rememberFilePicker(
  mimeTypes: ImmutableList<String>,
  extension: String,
  title: String,
  onPick: (open: () -> Source) -> Unit,
): FilePicker {
  val controller = LocalUIViewController.current
  val currentOnPick by rememberUpdatedState(onPick)
  return remember(controller, extension) {
    IosFilePicker(controller, extension, onPick = { open -> currentOnPick(open) })
  }
}

private class IosFilePicker(
  private val controller: UIViewController,
  private val extension: String,
  private val onPick: (open: () -> Source) -> Unit,
) : FilePicker {
  // The picker only holds a weak reference to its delegate
  private val delegate = Delegate()

  override fun pick() {
    val type = UTType.typeWithFilenameExtension(extension) ?: UTTypeData
    // iOS copies the file into the app's temp directory, so it can be read at any time
    val picker =
      UIDocumentPickerViewController(forOpeningContentTypes = listOf(type), asCopy = true)
    picker.delegate = delegate
    controller.presentOnTop(picker)
  }

  private inner class Delegate : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
      controller: UIDocumentPickerViewController,
      didPickDocumentsAtURLs: List<*>,
    ) {
      val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
      val path = url?.path?.toPath() ?: return
      onPick { FileSystem.SYSTEM.source(path) }
    }
  }
}
