plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    api(libs.ktor.contentNegotiation)
    api(libs.ktor.core)
    api(libs.okio)
    api(project(":aktual-api"))
    api(project(":aktual-apilog"))
    api(project(":aktual-budget:data:proto"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-core:utils"))
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.ktor.logging)
    implementation(libs.ktor.serialization.json)
    implementation(project(":aktual-apilog:capture"))
    implementation(project(":aktual-logging"))
    implementation(project(":aktual-theme"))
  }

  commonTestDependencies {
    implementation(libs.kotlinx.datetime)
    implementation(libs.ktor.test)
    implementation(project(":aktual-test"))
    implementation(project(":aktual-test:api"))
  }
}
