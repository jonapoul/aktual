plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.datetime)
    api(libs.okio)
    api(project(":aktual-logging"))
    implementation(project(":aktual-core:model"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
