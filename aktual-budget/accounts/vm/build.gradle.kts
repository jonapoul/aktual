plugins {
  id("aktual.module.viewmodel")
  id("aktual.convention.db-test")
}

kotlin {
  commonMainDependencies {
    api(project(":aktual-budget:accounts"))
    api(project(":aktual-budget:banksync"))
    api(project(":aktual-budget:transactions"))
    implementation(libs.metrox.viewmodel)
  }

  commonTestDependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.runtime)
    implementation(project(":aktual-budget:accounts:impl"))
    implementation(project(":aktual-budget:banksync:impl"))
    implementation(project(":aktual-budget:transactions:impl"))
  }
}
