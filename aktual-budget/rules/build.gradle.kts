plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.immutable)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:model"))
    implementation(libs.kotlinx.serialization.core)
    implementation(project(":aktual-logging"))
  }
}
