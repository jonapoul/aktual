plugins { id("aktual.module.compose") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-test:compose"))
    implementation(project(":aktual-app:nav"))
    implementation(project(":aktual-core:ui"))
  }

  // Paging collects on Dispatchers.Main, which the desktop app gets from Swing
  desktopMainDependencies {
    implementation(libs.kotlinx.coroutines.swing)
  }
}
