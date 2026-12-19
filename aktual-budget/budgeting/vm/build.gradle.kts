plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:budgeting"))
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:utils"))
  }

  commonTestDependencies {
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:budgeting:impl"))
  }
}
