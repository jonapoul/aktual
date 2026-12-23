package aktual.test

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import okio.FileSystem

fun TestScope.buildPreferences(
  coroutineContext: CoroutineContext = EmptyCoroutineContext,
): DataStore<Preferences> {
  val dir = createTempDirectory()
  this.coroutineContext.job.invokeOnCompletion {
    runCatching { FileSystem.SYSTEM.deleteRecursively(dir) }
  }
  return PreferenceDataStoreFactory.createWithPath(
    produceFile = { dir / "test.preferences_pb" },
    scope = this + coroutineContext,
  )
}
