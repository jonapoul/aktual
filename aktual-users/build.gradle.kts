plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(project(":aktual-core:model"))
    implementation(project(":aktual-di:core"))
  }
}
