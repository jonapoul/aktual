plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-api"))
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-prefs"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okio)
    implementation(project(":aktual-budget:data:proto"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.kotlinx.immutable)
    implementation(libs.sqldelight.async)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-prefs:impl"))
    implementation(project(":aktual-test"))
  }
}
