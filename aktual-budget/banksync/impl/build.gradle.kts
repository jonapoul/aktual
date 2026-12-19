plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:banksync"))
    api(project(":aktual-budget:transactions"))
    api(project(":aktual-budget:utils"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-budget:transactions:impl"))
    implementation(project(":aktual-test"))
  }
}
