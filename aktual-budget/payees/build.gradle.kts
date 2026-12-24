plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.immutable)
    api(project(":aktual-budget:model"))
    api(project(":aktual-core:model"))
  }
}
