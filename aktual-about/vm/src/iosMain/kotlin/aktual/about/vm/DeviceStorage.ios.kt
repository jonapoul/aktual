package aktual.about.vm

import aktual.core.model.Bytes
import aktual.core.model.bytes
import kotlinx.cinterop.ExperimentalForeignApi
import okio.Path
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSystemSize
import platform.Foundation.NSNumber

@OptIn(ExperimentalForeignApi::class)
internal actual fun deviceStorage(path: Path): Bytes {
  val attributes =
    NSFileManager.defaultManager.attributesOfFileSystemForPath(path.toString(), error = null)
  val size = attributes?.get(NSFileSystemSize) as? NSNumber
  return (size?.longLongValue ?: 0L).bytes
}
