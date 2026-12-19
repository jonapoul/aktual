plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:model"))
    compileOnly(libs.androidx.compose.annotation)
  }
}
