plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.compose.foundation)
    api(libs.compose.ui)
    api(project(":aktual-budget:rules:vm"))
    api(project(":aktual-core:nav"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.metrox.viewmodel)
    implementation(libs.shimmer)
    implementation(project(":aktual-budget:rules:components"))
    implementation(project(":aktual-budget:schedules:components"))
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:ui"))
  }

  desktopTestDependencies {
    implementation(project(":aktual-test:readme"))
  }
}
