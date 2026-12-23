plugins {
  id("aktual.module.kotlin")
  id("aktual.convention.db-test")
  alias(libs.plugins.sqldelight)
  idea
}

sqldelight {
  databases {
    register("ApiLogDatabase") {
      packageName = "aktual.apilog.db"
      schemaOutputDirectory = file("src/commonMain/sqldelight/schemas")
      verifyMigrations = true
      verifyDefinitions = true
      generateAsync = true
      dialect(libs.sqldelight.dialect)
    }
  }
}

// Run SQLDelight interface generation on every IDE sync
tasks.named("prepareKotlinIdeaImport") {
  dependsOn("generateSqlDelightInterface")
}

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.okio)
    api(libs.sqldelight.runtime)
    api(project(":aktual-apilog"))
    api(project(":aktual-core:utils"))
    api(project(":aktual-prefs"))
    implementation(libs.androidx.sqliteBundled)
    implementation(libs.sqldelight.async)
    implementation(libs.sqldelight.coroutines)
    implementation(libs.sqldelight.driver.androidx)
    implementation(project(":aktual-di:core"))
    implementation(project(":aktual-logging"))
  }

  commonTestDependencies {
    implementation(libs.androidx.datastore.core)
    implementation(project(":aktual-prefs:impl"))
    implementation(project(":aktual-test"))
  }

  sourceSets.named("jvmSharedTest") {
    dependencies { implementation(libs.sqldelight.driver.sqlite) }
  }
}
