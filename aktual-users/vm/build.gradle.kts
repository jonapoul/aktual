plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-api"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-users"))
    implementation(project(":aktual-core:utils"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.kotlinx.datetime)
  }
}
