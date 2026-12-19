@file:Suppress("UnstableApiUsage")

import aktual.gradle.ConventionLicensee.Companion.LICENSEE_REPORT_ASSET_NAME
import aktual.gradle.gitVersionCode
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.gradle.internal.os.OperatingSystem
import org.jetbrains.compose.desktop.application.dsl.AotMode
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask

plugins {
  id("aktual.module.jvm")
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.kotlin.compose)
  id("aktual.convention.compose")
}

// Same as gitVersionDate in blueprint, but with the year stripped from 2026 -> 26. Reading git only
// on CI stops each local commit invalidating the configuration cache
val appVersionName =
  providers
    .environmentVariable("CI")
    .flatMap { gitVersionCode() }
    .map { seconds ->
      val date = Instant.ofEpochSecond(seconds.toLong()).atZone(ZoneOffset.UTC).toLocalDate()
      "%02d.%02d.%02d".format(Locale.ROOT, date.year % 100, date.monthValue, date.dayOfMonth)
    }
    .orElse("1.0.0")

compose.desktop {
  application {
    mainClass = "aktual.app.desktop.MainKt"

    jvmArgs(
      // Make sure java.sql.DriverManager is included
      "--add-modules",
      "java.sql",
      "-XX:+UseStringDeduplication",
    )

    buildTypes.release.proguard {
      version = libs.proguard.map { it.version }
      obfuscate = true
      optimize = true
      configurationFiles.from(file("proguard-rules.pro"), file("../common-rules.pro"))
    }

    buildTypes.release.aot { mode = AotMode.AotPrebuild }

    nativeDistributions {
      targetFormats(
        // windows
        TargetFormat.Exe,
        TargetFormat.Msi,

        // mac
        TargetFormat.Dmg,
        TargetFormat.Pkg,

        // linux
        TargetFormat.Deb,
        TargetFormat.Rpm,
      )

      // Package metadata
      packageName = "Aktual Desktop"
      packageVersion = appVersionName.get()
      description = "Desktop app for the Actual budgeting software"
      licenseFile = rootProject.isolated.projectDirectory.file("LICENSE.txt")

      // JDK modules, jdk.unsupported has the sun.misc.Unsafe that DataStore needs
      modules("java.sql", "jdk.httpserver", "jdk.unsupported")

      val icon =
        rootProject.isolated.projectDirectory.file(
          "aktual-core/l10n/src/commonMain/composeResources/drawable/app_icon_192.png",
        )

      windows {
        menu = true
        // see https://wixtoolset.org/documentation/manual/v3/howtos/general/generate_guids.html
        upgradeUuid = "a61b72be-1b0c-4de5-9607-791c17687428"
        iconFile = file("icons/icon.ico")
      }

      macOS {
        bundleID = "aktual.app.desktop"
        iconFile = file("icons/icon.icns")
      }

      linux {
        packageName = "aktual.app.desktop"
        iconFile = icon
        shortcut = true
        debMaintainer = "Jon Poulton <jpoulton@pm.me>"
        appCategory = "Utility"
      }
    }
  }
}

// jpackage's own output filenames don't include os/arch, so distributables for different
// platforms all end up with the same name. Rename them after packaging.
val os = OperatingSystem.current()
val artifactOs =
  when {
    os.isWindows -> "windows"
    os.isMacOsX -> "macos"
    else -> "linux"
  }

val artifactArch =
  when (val arch = System.getProperty("os.arch")) {
    "x86_64",
    "amd64" -> "x64"
    "aarch64",
    "arm64" -> "arm64"
    else -> arch ?: "unknown"
  }

tasks.withType<AbstractJPackageTask>().configureEach {
  doLast {
    // The app image is a folder, and fileExt throws for it
    if (targetFormat == TargetFormat.AppImage) return@doLast
    val ext = targetFormat.fileExt.removePrefix(".")
    val destDir = destinationDir.get().asFile
    val candidates = destDir.listFiles { f -> f.extension.equals(ext, ignoreCase = true) }.orEmpty()
    val produced = candidates.singleOrNull()
    if (produced == null) {
      logger.warn(
        "Skipping artifact rename for {}: expected exactly one .{} file in {}, found {}",
        name,
        ext,
        destDir,
        candidates.size,
      )
      return@doLast
    }

    val artifactName = "aktual-desktop-${appVersionName.get()}-$artifactOs-$artifactArch.$ext"
    val renamed = produced.renameTo(destDir.resolve(artifactName))
    if (!renamed) {
      logger.warn("Failed to rename artifact {} to {} for {}", produced, artifactName, name)
    }
  }
}

val copyLicenseeReportToResources =
  tasks.register("copyLicenseeReportToResources", Copy::class) {
    from(tasks.licensee.map { it.jsonOutput })
    into(layout.buildDirectory.dir("generated/licensee"))
    rename { LICENSEE_REPORT_ASSET_NAME }
  }

sourceSets.main.configure { resources.srcDir(copyLicenseeReportToResources) }

afterEvaluate {
  // Can't remove this afterEvaluate because apparently the compose plugin doesn't create the task
  // in a normal way
  tasks.named("proguardReleaseJars").configure {
    // Proguard won't create the path for us...
    val outputsDir = layout.buildDirectory.dir("outputs")
    doFirst { outputsDir.get().asFile.mkdirs() }
  }
}

dependencies {
  implementation(project(":aktual-app:di"))
  implementation(project(":aktual-app:nav"))
  implementation(project(":aktual-app:ui-app"))
  implementation(project(":aktual-app:ui-budget"))
  implementation(project(":aktual-core:jvm"))
  implementation(project(":aktual-logging"))
  implementation(project(":aktual-prefs:components"))
  implementation(libs.androidx.datastore.core)
  implementation(libs.androidx.datastore.prefsCore)
  implementation(libs.androidx.lifecycle.viewmodel)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.compose.foundation)
  implementation(libs.compose.ui)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.ktor.core)
  implementation(libs.metrox.viewmodel)
  implementation(libs.metrox.viewmodel.compose)
  implementation(libs.okio)
  implementation(libs.sqldelight.runtime)
  runtimeOnly(libs.kotlinx.coroutines.swing)
}
