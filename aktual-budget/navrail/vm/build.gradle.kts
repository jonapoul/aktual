plugins {
  id("aktual.module.viewmodel")
  id("aktual.convention.db-test")
}

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:schedules"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-core:nav"))
    api(project(":aktual-prefs"))
    implementation(libs.okio)
    implementation(project(":aktual-budget:banksync"))
    implementation(project(":aktual-budget:data:db"))
    implementation(project(":aktual-logging"))
    implementation(project(":aktual-users"))
  }

  commonTestDependencies {
    implementation(libs.androidx.datastore.core)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-prefs:impl"))
  }
}
