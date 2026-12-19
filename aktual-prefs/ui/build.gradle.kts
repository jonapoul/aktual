plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.compose.foundation)
    api(project(":aktual-core:nav"))
    api(project(":aktual-prefs:vm"))
    implementation(libs.colorpicker)
    implementation(libs.haze.core)
    implementation(libs.kotlinx.datetime)
    implementation(libs.metrox.viewmodel)
    implementation(libs.shimmer)
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:ui"))
    implementation(project(":aktual-prefs:components"))
  }

  desktopTestDependencies {
    implementation(project(":aktual-test:readme"))
  }
}
