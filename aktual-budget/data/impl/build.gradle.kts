plugins {
  id("aktual.module.kotlin")
  id("aktual.convention.db-test")
  alias(libs.plugins.wire)
}

wire { kotlin {} }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.okio)
    api(libs.sqldelight.runtime)
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:data:encryption"))
    api(project(":aktual-budget:data:proto"))
    api(project(":aktual-budget:utils"))
    implementation(libs.androidx.sqliteBundled)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.async)
    implementation(libs.sqldelight.driver.androidx)
    implementation(project(":aktual-logging"))
  }

  iosMainDependencies {
    implementation(libs.cryptography.cryptokit)
  }

  commonTestDependencies {
    implementation(libs.kotlinx.immutable)
    implementation(project(":aktual-test"))
  }
}
