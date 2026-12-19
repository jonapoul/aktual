plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-api"))
    api(project(":aktual-core:utils"))
    implementation(libs.kotlinx.serialization.core)
  }
}
