plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.coroutines.core)
    api(project(":aktual-core:model"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.okio)
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
