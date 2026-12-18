plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:budgeting"))
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:utils"))
    implementation(libs.kotlinx.immutable)
    implementation(project(":aktual-budget:rules"))
    implementation(project(":aktual-prefs"))
  }

  commonTestDependencies {
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-test"))
  }
}
