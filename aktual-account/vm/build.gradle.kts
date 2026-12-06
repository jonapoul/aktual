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
    implementation(project(":aktual-api:impl"))
    implementation(project(":aktual-app:di"))
    implementation(project(":aktual-test:api"))
  }

  androidHostTestDependencies {
    implementation(project(":aktual-core:android"))
  }
}
