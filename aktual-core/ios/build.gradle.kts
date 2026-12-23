plugins {
  id("aktual.module.ios")
}

kotlin {
  iosMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.okio)
    api(project(":aktual-core:l10n"))
    api(project(":aktual-logging:impl"))
    api(project(":aktual-prefs"))
    implementation(project(":aktual-di:core"))
  }

  iosTestDependencies {
    implementation(project(":aktual-test"))
  }
}
