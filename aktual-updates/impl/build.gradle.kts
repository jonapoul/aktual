plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(project(":aktual-prefs"))
    api(project(":aktual-updates"))
    api(project(":github-api"))
    implementation(libs.ktor.core)
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.test)
    implementation(project(":aktual-test"))
    implementation(project(":aktual-test:api"))
    implementation(project(":github-api:impl"))
  }
}
