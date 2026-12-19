plugins {
  id("aktual.module.kotlin")
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.core)
    compileOnly(libs.androidx.compose.annotation)
    implementation(project(":aktual-core:model"))
  }
}
