plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-api"))
    api(project(":aktual-budget:transactions"))
    api(project(":aktual-core:l10n"))
    api(project(":aktual-di:runlevel"))
    api(project(":aktual-prefs"))
    api(project(":aktual-theme"))
    api(project(":aktual-updates"))
    implementation(libs.compose.resources)
  }

  commonTestDependencies {
    implementation(libs.androidx.datastore.core)
    implementation(project(":aktual-prefs:impl"))
  }
}
