plugins {
  id("aktual.module.ios")
}

kotlin {
  sourceSets.named("iosMain") {
    dependencies {
      api(project(":aktual-core:l10n"))
      api(project(":aktual-logging:impl"))
      api(project(":aktual-prefs"))
      api(libs.kotlinx.coroutines.core)
      api(libs.okio)
      implementation(project(":aktual-di:core"))
    }
  }

  sourceSets.named("iosTest") {
    dependencies {
      implementation(project(":aktual-test"))
    }
  }
}
