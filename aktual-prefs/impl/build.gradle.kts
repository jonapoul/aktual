plugins {
  id("aktual.module.kotlin")
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.datastore.core)
    api(libs.androidx.datastore.prefsCore)
    api(libs.kotlinx.coroutines.core)
    api(libs.okio)
    api(project(":aktual-prefs"))
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-theme:model"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
