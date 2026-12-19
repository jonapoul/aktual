plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:schedules"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-prefs"))
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
  }

  commonTestDependencies {
    implementation(libs.androidx.datastore.core)
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-budget:schedules:impl"))
    implementation(project(":aktual-budget:transactions:impl"))
    implementation(project(":aktual-prefs:impl"))
  }
}
