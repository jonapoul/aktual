package aktual.about.vm

import aktual.core.model.Bytes
import okio.Path

/** Total size of the disk or partition holding [path], or zero if there's nothing there. */
internal expect fun deviceStorage(path: Path): Bytes
