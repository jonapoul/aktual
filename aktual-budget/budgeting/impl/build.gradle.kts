plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:budgeting"))
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:rules"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-prefs"))
    implementation(libs.kotlinx.immutable)
    implementation(libs.kotlinx.serialization.json)
  }

  commonTestDependencies {
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-test"))
  }
}
