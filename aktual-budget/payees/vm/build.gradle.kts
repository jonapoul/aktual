plugins {
  id("aktual.module.viewmodel")
  id("aktual.convention.db-test")
}

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:payees"))
    api(project(":aktual-budget:rules"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-prefs"))
    implementation(libs.metrox.viewmodel)
  }

  commonTestDependencies {
    implementation(libs.androidx.datastore.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:payees:impl"))
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-prefs:impl"))
  }
}
