plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.compose.foundation)
    api(libs.kotlinx.datetime)
    api(libs.vico)
    api(project(":aktual-budget:reports"))
    api(project(":aktual-core:ui"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.markdown.core)
    implementation(libs.markdown.m3)
    implementation(libs.shimmer)
    implementation(project(":aktual-budget:rules:components"))
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
  }
}
