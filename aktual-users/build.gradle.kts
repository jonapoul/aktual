plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-core:model"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(project(":aktual-di:core"))
  }
}
