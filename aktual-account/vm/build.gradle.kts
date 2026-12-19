plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-api"))
    api(project(":aktual-budget:demo"))
    api(project(":aktual-prefs"))
    implementation(libs.androidx.datastore.core)
    implementation(libs.ktor.core)
  }

  commonTestDependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.test)
    implementation(project(":aktual-api:impl"))
    implementation(project(":aktual-prefs:impl"))
    implementation(project(":aktual-test:api"))
  }

  androidHostTestDependencies {
    implementation(libs.androidx.datastore.prefsCore)
    implementation(libs.okio)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-app:di"))
    implementation(project(":aktual-core:android"))
  }
}
