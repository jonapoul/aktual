plugins {
  id("aktual.module.jvm")
  alias(libs.plugins.kotlin.serialization)
}

dependencies {
  api(project(":aktual-core:l10n"))
  api(project(":aktual-logging:impl"))
  api(project(":aktual-prefs"))
  api(libs.androidx.datastore.core)
  api(libs.androidx.datastore.prefsCore)
  api(libs.compose.ui)
  api(libs.compose.uiUnit)
  api(libs.kotlinx.coroutines.core)
  api(libs.logcat)
  api(libs.okio)
  implementation(project(":aktual-di:core"))
  implementation(project(":aktual-prefs:impl"))
  implementation(libs.compose.resources)
  implementation(libs.kotlinx.datetime)
  implementation(libs.kotlinx.serialization.json)
  testImplementation(project(":aktual-logging"))
  testImplementation(project(":aktual-test"))
  testImplementation(kotlin("test"))
}
