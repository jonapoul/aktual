plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.metrox.viewmodel)
    api(libs.sqldelight.runtime)
    api(project(":aktual-budget:utils"))
    implementation(libs.androidx.lifecycle.viewmodel)
  }
}
