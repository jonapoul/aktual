plugins {
  id("aktual.module.kotlin")
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.core)
    implementation(project(":aktual-core:model"))
  }
}
