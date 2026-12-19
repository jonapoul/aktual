plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:rules:impl"))
    api(project(":aktual-budget:transactions"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(libs.kotlinx.immutable)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.sqldelight.async)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-test"))
  }
}
