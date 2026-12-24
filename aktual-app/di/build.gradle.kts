import aktual.gradle.gitVersionCode
import aktual.gradle.gitVersionDate
import aktual.gradle.gitVersionHash
import blueprint.core.getOptional
import blueprint.core.localProperties

plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.datastore.core)
    api(libs.androidx.datastore.prefs)
    api(libs.androidx.datastore.prefsCore)
    api(libs.compose.resources)
    api(libs.kotlinx.coroutines.core)
    api(libs.ktor.core)
    api(libs.sqldelight.runtime)
    api(project(":aktual-about:data"))
    api(project(":aktual-api:impl"))
    api(project(":aktual-apilog:impl"))
    api(project(":aktual-budget:accounts:impl"))
    api(project(":aktual-budget:banksync:impl"))
    api(project(":aktual-budget:budgeting:impl"))
    api(project(":aktual-budget:data:impl"))
    api(project(":aktual-budget:demo:impl"))
    api(project(":aktual-budget:payees:impl"))
    api(project(":aktual-budget:schedules:impl"))
    api(project(":aktual-budget:sync"))
    api(project(":aktual-budget:tags:impl"))
    api(project(":aktual-budget:transactions:impl"))
    api(project(":aktual-core:l10n"))
    api(project(":aktual-di:bindings"))
    api(project(":aktual-di:runlevel:impl"))
    api(project(":aktual-prefs:budget"))
    api(project(":aktual-prefs:impl"))
    api(project(":aktual-theme:impl"))
    api(project(":aktual-updates:impl"))
    api(project(":aktual-users"))
    api(project(":aktual-users:impl"))
    api(project(":github-api:impl"))
    api(project(":openstreetmap-api:impl"))
    implementation(libs.kotlinx.serialization.json)
  }

  commonTestDependencies {
    implementation(libs.ktor.test)
  }
}

buildConfig {
  packageName("aktual.app.di")
  useKotlinOutput { topLevelConstants = true }

  // Set by CI's iOS simulator builds. The real values change on every build, so linking the
  // framework, which takes about 10 minutes, would never come from the build cache
  if (providers.gradleProperty("aktual.fixedBuildInfo").orNull.toBoolean()) {
    buildConfigField("BUILD_TIME_MS", 0L)
    buildConfigField("GIT_HASH", "0".repeat(40))
    buildConfigField("VERSION_CODE", 1)
    buildConfigField("VERSION_NAME", "1970.01.01")
  } else {
    buildConfigField("BUILD_TIME_MS", providers.provider { System.currentTimeMillis() })
    buildConfigField("GIT_HASH", gitVersionHash())
    buildConfigField("VERSION_CODE", gitVersionCode())
    buildConfigField("VERSION_NAME", gitVersionDate())
  }

  with(localProperties()) {
    buildConfigField("DEFAULT_PASSWORD", getOptional("aktual.defaultPassword"))
    buildConfigField("DEFAULT_URL", getOptional("aktual.defaultUrl"))
  }
}
