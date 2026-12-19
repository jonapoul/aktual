plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.okio)
    api(project(":aktual-api"))
    api(project(":aktual-budget:data:encryption"))
    api(project(":aktual-core:utils"))
    api(project(":aktual-di:runlevel"))
    api(project(":aktual-prefs"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.core)
  }

  commonTestDependencies {
    implementation(libs.androidx.datastore.core)
    implementation(libs.ktor.test)
    implementation(project(":aktual-api:impl"))
    implementation(project(":aktual-budget:data:impl"))
    implementation(project(":aktual-prefs:impl"))
    implementation(project(":aktual-test:api"))
  }
}
