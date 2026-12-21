plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(project(":aktual-api"))
    compileOnly(libs.androidx.compose.annotation)
  }
}
