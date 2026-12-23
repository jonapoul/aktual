plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.ktor.core)
    api(libs.okio)
    api(project(":aktual-budget:utils"))
    api(project(":aktual-core:tls"))
    api(project(":aktual-core:utils"))
    implementation(libs.ktor.engineDefaults)
    implementation(project(":aktual-logging"))
  }

  iosMainDependencies {
    implementation(libs.ktor.darwin)
  }

  sourceSets.named("jvmSharedMain") {
    dependencies { implementation(libs.okhttp) }
  }
}
