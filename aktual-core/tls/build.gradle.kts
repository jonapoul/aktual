plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(project(":aktual-core:model"))
    implementation(project(":aktual-core:utils"))
    implementation(project(":aktual-di:core"))
  }
}
