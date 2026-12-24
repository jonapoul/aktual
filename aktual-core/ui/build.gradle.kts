plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.compose.foundation)
    api(libs.compose.material3)
    api(libs.compose.material3WindowSize)
    api(libs.compose.ui)
    api(libs.compose.uiToolingPreview)
    api(libs.haze.blur)
    api(libs.haze.core)
    api(libs.haze.glass)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.immutable)
    api(libs.shimmer)
    api(project(":aktual-budget:model"))
    api(project(":aktual-core:utils"))
    api(project(":aktual-theme"))
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.navigationevent.compose)
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-logging"))
  }

  androidMainDependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.core)
    implementation(libs.androidx.coreKtx)
  }
}
