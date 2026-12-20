plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.ktor.core)
    api(project(":aktual-apilog"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okio)
    implementation(project(":aktual-core:utils"))
  }

  commonTestDependencies {
    implementation(libs.ktor.test)
    implementation(project(":aktual-test"))
  }
}
