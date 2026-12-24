plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.immutable)
    api(project(":aktual-budget:schedules"))
    api(project(":aktual-budget:transactions"))
    api(project(":aktual-budget:utils"))
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-budget:transactions:impl"))
    implementation(project(":aktual-test"))
  }
}
