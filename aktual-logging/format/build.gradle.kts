plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.okio)
    api(project(":aktual-logging"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(project(":aktual-core:model"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
