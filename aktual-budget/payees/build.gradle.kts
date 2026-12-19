plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.immutable)
    api(project(":aktual-budget:model"))
    api(project(":aktual-core:model"))
    compileOnly(libs.androidx.compose.annotation)
  }
}
