plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.coroutines.core)
    api(project(":aktual-api"))
  }
}
