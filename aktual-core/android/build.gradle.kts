plugins { id("aktual.module.android") }

dependencies {
  api(project(":aktual-logging:impl"))
  api(project(":aktual-prefs"))
  api(libs.kotlinx.coroutines.core)
  api(libs.logcat)
  api(libs.okio)
  implementation(project(":aktual-di:core"))
  implementation(project(":aktual-logging"))
  implementation(libs.androidx.core)
  testImplementation(kotlin("test-junit"))
}
