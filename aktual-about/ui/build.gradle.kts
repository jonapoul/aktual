plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.compose.foundation)
    api(libs.compose.ui)
    api(libs.kotlinx.datetime)
    api(project(":aktual-about:vm"))
    api(project(":aktual-core:nav"))
    implementation(libs.androidx.compose.annotation)
    implementation(libs.shimmer)
    implementation(project(":aktual-about:components"))
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-logging"))
  }
}
