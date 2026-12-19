plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.immutable)
    api(project(":aktual-budget:model"))
    compileOnly(libs.androidx.compose.annotation)
  }
}
