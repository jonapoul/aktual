plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:accounts"))
    api(project(":aktual-budget:transactions"))
    api(project(":aktual-budget:utils"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
  }

  commonTestDependencies {
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:transactions:impl"))
    implementation(project(":aktual-test"))
  }
}
