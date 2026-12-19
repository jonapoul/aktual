plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.compose.animation)
    api(libs.compose.foundation)
    api(project(":aktual-budget:demo"))
    api(project(":aktual-budget:navrail:vm"))
    api(project(":aktual-updates:vm"))
    implementation(libs.compose.navigation3.ui)
    implementation(libs.compose.runtime)
    implementation(libs.compose.viewmodelNavigation3)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-account:components"))
    implementation(project(":aktual-budget:accounts:components"))
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:ui"))
  }

  androidHostTestDependencies {
    implementation(libs.kotlinx.datetime)
  }
}
