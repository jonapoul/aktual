plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    implementation(project(":aktual-api"))
    implementation(project(":aktual-core:utils"))
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-logging"))
    implementation(project(":aktual-users"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
