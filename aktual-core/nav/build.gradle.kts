plugins {
  id("aktual.module.compose")
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.compose.runtime)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.core)
    api(project(":aktual-budget:model"))
    api(project(":aktual-core:utils"))
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-logging"))
  }
}
