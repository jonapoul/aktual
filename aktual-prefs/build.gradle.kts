plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.coroutines.core)
    api(libs.okio)
    api(project(":aktual-budget:model"))
    api(project(":aktual-core:tls"))
    api(project(":aktual-core:utils"))
  }
}
