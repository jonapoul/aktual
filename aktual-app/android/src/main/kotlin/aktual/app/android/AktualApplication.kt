package aktual.app.android

import aktual.log
import aktual.logging.AktualAndroidLogcatLogger
import aktual.logging.CrashReportWriter
import aktual.logging.CrashReporter
import aktual.logging.KermitFileLogger
import aktual.logging.LogPriority
import aktual.logging.LogSinks
import android.app.Application
import android.os.Build.MANUFACTURER
import android.os.Build.MODEL
import android.os.Build.VERSION.RELEASE
import android.os.Build.VERSION.SDK_INT
import android.os.StrictMode
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.android.MetroAppComponentProviders
import dev.zacsweers.metrox.android.MetroApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AktualApplication : Application(), MetroApplication {
  private val graph by lazy { createGraphFactory<AndroidAppGraph.Factory>().create(context = this) }
  override val appComponentProviders: MetroAppComponentProviders
    get() = graph

  override fun onCreate() {
    if (BuildConfig.DEBUG) {
      StrictMode.setThreadPolicy(threadPolicy())
      StrictMode.setVmPolicy(vmPolicy())
    }

    @Suppress("InjectDispatcher")
    CoroutineScope(Dispatchers.Default).launch { graph.initialiser(graph) }

    super.onCreate()

    val logStorage = graph.logStorage
    val minPriority = LogPriority.VERBOSE
    with(LogSinks) {
      add(AktualAndroidLogcatLogger(minPriority))
      add(KermitFileLogger(logStorage, minPriority))
    }

    val buildConfig = graph.buildConfig
    CrashReporter(
        CrashReportWriter(
          storage = logStorage,
          version = "${buildConfig.versionName} (${buildConfig.gitHash})",
          platform = "Android $RELEASE (API $SDK_INT), $MANUFACTURER $MODEL",
        ),
      )
      .install()

    log.i { "onCreate" }
    log.d { "buildConfig = $buildConfig" }
  }
}
