plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.alakazam.kotlin)
    api(project(":aktual-core:model"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(project(":aktual-di:core"))
  }
}
