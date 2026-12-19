plugins { id("aktual.module.compose") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-test:compose"))
  }

  // Paging collects on Dispatchers.Main, which the desktop app gets from Swing
  desktopMainDependencies {
    api(libs.compose.uiTest)
    implementation(libs.haze.core)
    implementation(project(":aktual-app:nav"))
    runtimeOnly(libs.kotlinx.coroutines.swing)
  }
}
