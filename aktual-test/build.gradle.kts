plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(kotlin("test"))
    api(libs.androidx.datastore.core)
    api(libs.androidx.datastore.prefsCore)
    api(libs.assertk)
    api(libs.burst)
    api(libs.burstCoroutines)
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.coroutines.test)
    api(libs.kotlinx.datetime)
    api(libs.okio)
    api(libs.turbine)
    api(project(":aktual-apilog"))
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-di:runlevel"))
    api(project(":aktual-logging"))
    api(project(":aktual-prefs"))
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.immutable)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sqldelight.async)
    implementation(libs.sqldelight.runtime)
  }

  sourceSets.named("jvmSharedMain") {
    dependencies {
      api(libs.junit)
      implementation(libs.sqldelight.driver.sqlite)
    }
  }

  sourceSets.named("iosMain") {
    dependencies {
      implementation(libs.androidx.sqliteBundled)
      implementation(libs.sqldelight.driver.androidx)
    }
  }
}
