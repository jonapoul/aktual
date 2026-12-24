package aktual.core.ui

import aktual.log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.IOException
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

@Composable
actual fun rememberFileExportHandler(mimeType: String, saveTitle: String): FileExportHandler {
  val controller = LocalUIViewController.current
  val scope = rememberCoroutineScope()
  return remember(controller, scope) { IosFileExportHandler(controller, scope) }
}

@Suppress("InjectDispatcher")
private class IosFileExportHandler(
  private val controller: UIViewController,
  private val scope: CoroutineScope,
) : FileExportHandler {
  private val directory = ExportDirectory()

  override val canShare = true

  override fun share(file: ExportFile) =
    export(file) { url ->
      UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
        .also(::centreOnIpad)
    }

  override fun save(file: ExportFile) =
    export(file) { url ->
      UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)
    }

  // Both of these need the file to exist before asking where it should go
  private fun export(file: ExportFile, screen: (NSURL) -> UIViewController) {
    scope.launch {
      val path =
        try {
          withContext(Dispatchers.IO) { directory.write(file) }
        } catch (e: IOException) {
          log.e(TAG, e) { "Failed writing ${file.fileName} to export" }
          return@launch
        } finally {
          file.onDone()
        }
      controller.presentOnTop(screen(NSURL.fileURLWithPath("$path")))
    }
  }

  // iPads show the share sheet as a popover, and crash if it isn't attached to anything
  @OptIn(ExperimentalForeignApi::class)
  private fun centreOnIpad(sheet: UIActivityViewController) {
    val popover = sheet.popoverPresentationController ?: return
    val view = controller.view
    popover.sourceView = view
    popover.sourceRect =
      view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
    popover.permittedArrowDirections = 0u
  }

  private companion object {
    const val TAG = "IosFileExportHandler"
  }
}
