plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.ktor.core)
    api(libs.okio)
    api(project(":aktual-budget:utils"))
    api(project(":aktual-core:tls"))
    api(project(":aktual-core:utils"))
    implementation(libs.ktor.engineDefaults)
    implementation(libs.okhttp)
    implementation(project(":aktual-logging"))
  }
}
