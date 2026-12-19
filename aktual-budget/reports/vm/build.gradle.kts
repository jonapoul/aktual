plugins {
  id("aktual.module.viewmodel")
  alias(libs.plugins.fallbackSerializer)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:reports"))
    api(project(":aktual-budget:rules"))
    api(project(":aktual-budget:tags"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-core:l10n"))
    api(project(":aktual-prefs"))
    implementation(libs.compose.resources)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.sqldelight.async)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:budgeting"))
    implementation(project(":aktual-theme"))
  }

  commonTestDependencies {
    implementation(project(":aktual-budget:budgeting:impl"))
    implementation(project(":aktual-budget:rules:impl"))
  }
}
