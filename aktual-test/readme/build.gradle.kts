plugins { id("aktual.module.compose") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-test:compose"))
    implementation(project(":aktual-app:nav"))
    implementation(project(":aktual-core:ui"))
  }
}
