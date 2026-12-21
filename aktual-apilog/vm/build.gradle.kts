plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-apilog"))
    api(project(":aktual-core:model"))
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-budget:data:proto"))
    implementation(project(":aktual-prefs"))
  }

  commonTestDependencies {
    implementation(project(":aktual-prefs:impl"))
  }
}
