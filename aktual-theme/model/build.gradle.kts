plugins {
  id("aktual.module.kotlin")
  alias(libs.plugins.fallbackSerializer)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.compose.runtime)
    api(libs.compose.uiGraphics)
    api(libs.kotlinx.serialization.core)
    api(libs.kotlinx.serialization.json)
    implementation(project(":aktual-core:model"))
  }
}
