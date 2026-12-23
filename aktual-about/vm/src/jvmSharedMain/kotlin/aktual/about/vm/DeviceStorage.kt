package aktual.about.vm

import aktual.core.model.Bytes
import aktual.core.model.bytes
import okio.Path

internal actual fun deviceStorage(path: Path): Bytes = path.toFile().totalSpace.bytes
