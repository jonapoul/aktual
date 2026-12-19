plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:reports"))
    api(project(":aktual-budget:schedules"))
    api(project(":aktual-budget:utils"))
    implementation(project(":aktual-budget:banksync"))
    implementation(project(":aktual-budget:budgeting"))
    implementation(project(":aktual-budget:data:db"))
  }

  commonTestDependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:budgeting:impl"))
    implementation(project(":aktual-budget:schedules:impl"))
  }
}
