plugins { id("aktual.module.compose") }

compose.resources {
  generateResClass = always
  packageOfResClass = "aktual.budget.demo"
}

kotlin {
  android { androidResources.enable = true }

  commonMainDependencies {
    api(project(":aktual-api:impl"))
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:demo"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okio)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-logging"))
  }

  desktopTestDependencies {
    implementation(libs.kotlinx.datetime)
    implementation(libs.okio)
    implementation(libs.sqldelight.async)
    implementation(project(":aktual-budget:data:impl"))
  }
}
