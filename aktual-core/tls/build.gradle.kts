plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(project(":aktual-core:model"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(libs.kotlinx.datetime)
    implementation(libs.okio)
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
