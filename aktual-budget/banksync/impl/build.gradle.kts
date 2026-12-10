plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:banksync"))
    api(project(":aktual-budget:transactions"))
    api(project(":aktual-budget:utils"))
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(project(":aktual-budget:rules:impl"))
    implementation(project(":aktual-budget:transactions:impl"))
    implementation(project(":aktual-test"))
  }
}
