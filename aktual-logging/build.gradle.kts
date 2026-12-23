plugins { id("aktual.module.kotlin") }

kotlin {
  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
