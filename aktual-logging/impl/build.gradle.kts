plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.okio)
    api(project(":aktual-core:utils"))
    api(project(":aktual-logging"))
    api(project(":aktual-logging:format"))
    implementation(libs.kermit)
    implementation(libs.kotlinx.datetime)
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
