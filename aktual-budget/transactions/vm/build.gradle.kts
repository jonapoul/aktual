plugins {
  id("aktual.module.viewmodel")
  id("aktual.convention.db-test")
  alias(libs.plugins.kotlin.serialization)
}

buildConfig {
  packageName("aktual.budget.transactions.vm")
  useKotlinOutput { topLevelConstants = true }

  buildConfigField("PAGING_SIZE", expect<Int>())
  sourceSets {
    named("androidMain") { buildConfigField("PAGING_SIZE", 20) }
    named("desktopMain") { buildConfigField("PAGING_SIZE", 50) }
    named("iosMain") { buildConfigField("PAGING_SIZE", 20) }
  }
}

kotlin {
  commonMainDependencies {
    api(libs.androidx.paging.common)
    api(libs.compose.uiGraphics)
    api(libs.kotlinx.datetime)
    api(project(":aktual-budget:banksync"))
    api(project(":aktual-budget:payees"))
    api(project(":aktual-budget:schedules"))
    api(project(":aktual-budget:tags"))
    api(project(":aktual-budget:transactions"))
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":aktual-budget:budgeting"))
    implementation(project(":aktual-budget:utils"))
    implementation(project(":aktual-prefs"))
  }

  // Uses the full app graph, which has no iOS bindings yet
  sourceSets.named("jvmSharedTest") {
    dependencies {
      implementation(libs.androidx.datastore.prefsCore)
      implementation(libs.androidx.paging.testing)
      implementation(libs.ktor.core)
      implementation(libs.okio)
      implementation(libs.sqldelight.runtime)
      implementation(project(":aktual-app:di"))
      implementation(project(":aktual-budget:banksync:impl"))
      implementation(project(":aktual-budget:budgeting:impl"))
      implementation(project(":aktual-budget:payees:impl"))
      implementation(project(":aktual-budget:rules:impl"))
      implementation(project(":aktual-budget:schedules:impl"))
      implementation(project(":aktual-budget:tags:impl"))
      implementation(project(":aktual-budget:transactions:impl"))
      implementation(project(":aktual-di:runlevel"))
    }
  }

  androidHostTestDependencies {
    implementation(libs.kotlinx.serialization.core)
  }
}
