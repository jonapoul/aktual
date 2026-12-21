plugins {
  id("aktual.module.viewmodel")
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.datastore.core)
    api(libs.androidx.datastore.prefsCore)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.core)
    api(project(":aktual-about:data"))
    api(project(":aktual-di:runlevel"))
    api(project(":aktual-theme"))
    implementation(libs.okio)
    implementation(project(":aktual-apilog"))
  }
}
