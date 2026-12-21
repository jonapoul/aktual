plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.okio)
    api(project(":aktual-apilog"))
    api(project(":aktual-budget:data:proto"))
    api(project(":aktual-core:model"))
    api(project(":aktual-prefs"))
    implementation(libs.kotlinx.serialization.json)
  }

  commonTestDependencies {
    implementation(libs.androidx.datastore.core)
    implementation(project(":aktual-prefs:impl"))
  }
}
