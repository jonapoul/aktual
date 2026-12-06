plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-api"))
    implementation(libs.kotlinx.serialization.core)
    implementation(project(":aktual-core:utils"))
  }
}
