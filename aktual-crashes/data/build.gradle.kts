plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.okio)
    api(project(":aktual-core:utils"))
    api(project(":aktual-logging:format"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.ktor.core)
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
