plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.immutable)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:model"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(libs.kotlinx.serialization.core)
    implementation(project(":aktual-logging"))
  }
}
