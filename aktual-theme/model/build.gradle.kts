plugins {
  id("aktual.module.kotlin")
  alias(libs.plugins.fallbackSerializer)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.compose.uiGraphics)
    api(libs.kotlinx.serialization.core)
    api(libs.kotlinx.serialization.json)
    compileOnly(libs.compose.runtime)
    implementation(project(":aktual-core:model"))
  }
}
