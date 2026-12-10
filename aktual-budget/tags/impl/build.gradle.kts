plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:tags"))
    api(project(":aktual-budget:utils"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
