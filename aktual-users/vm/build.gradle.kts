plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-api"))
    api(project(":aktual-users"))
    implementation(project(":aktual-budget:utils"))
    implementation(project(":aktual-core:utils"))
    implementation(project(":aktual-logging"))
  }
}
