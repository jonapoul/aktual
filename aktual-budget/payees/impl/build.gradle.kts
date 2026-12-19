plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:payees"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-prefs"))
    api(project(":openstreetmap-api"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(libs.kotlinx.immutable)
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-test"))
  }
}
