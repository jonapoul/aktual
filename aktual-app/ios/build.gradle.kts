plugins {
  id("aktual.module.ios")
  alias(libs.plugins.kotlin.compose)
  id("aktual.convention.compose")
}

kotlin {
  // Linking this needs macOS
  listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
      baseName = "Aktual"
      isStatic = true
      binaryOption("bundleId", "aktual.app.ios")
    }
  }

  sourceSets.named("iosMain") {
    dependencies {
      implementation(project(":aktual-app:di"))
      implementation(project(":aktual-app:nav"))
      implementation(project(":aktual-app:ui-app"))
      implementation(project(":aktual-app:ui-budget"))
      implementation(project(":aktual-core:ios"))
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
    }
  }
}
