plugins { id("aktual.module.compose") }

kotlin {
  commonMainDependencies {
    api(libs.compose.foundation)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:rules"))
    implementation(libs.kotlinx.datetime)
    implementation(project(":aktual-budget:schedules:components"))
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:ui"))
  }
}
