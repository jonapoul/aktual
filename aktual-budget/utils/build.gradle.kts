plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.okio)
    api(project(":aktual-budget:model"))
    api(project(":aktual-core:model"))
    api(project(":aktual-di:core"))
    implementation(project(":aktual-core:utils"))
  }
}
