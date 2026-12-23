plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-api"))
    api(project(":aktual-core:utils"))
    api(project(":aktual-users"))
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
    implementation(project(":aktual-test:api"))
  }
}
