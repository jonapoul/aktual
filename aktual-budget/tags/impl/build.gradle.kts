plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:tags"))
    api(project(":aktual-budget:utils"))
  }

  commonTestDependencies {
    implementation(libs.compose.uiGraphics)
    implementation(project(":aktual-test"))
  }
}
