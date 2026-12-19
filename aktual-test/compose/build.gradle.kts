plugins { id("aktual.module.compose") }

kotlin {
  commonMainDependencies {
    api(libs.compose.resources)
    api(libs.compose.runtime)
    api(libs.compose.ui)
    api(libs.compose.uiTest)
    api(libs.compose.uiTestJunit4)
    api(libs.kotlinx.coroutines.test)
    implementation(project(":aktual-core:ui"))
  }

  androidMainDependencies {
    implementation(libs.haze.core)
  }
}
