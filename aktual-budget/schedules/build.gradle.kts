plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.immutable)
    api(project(":aktual-budget:model"))
  }
}
