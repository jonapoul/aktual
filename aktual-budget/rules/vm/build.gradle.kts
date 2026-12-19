plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.compose.resources)
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:rules"))
    api(project(":aktual-budget:schedules"))
    api(project(":aktual-budget:transactions"))
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-core:l10n"))
  }

  commonTestDependencies {
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-budget:schedules:impl"))
    implementation(project(":aktual-budget:transactions:impl"))
  }
}
