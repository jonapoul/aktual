plugins {
  id("aktual.module.kotlin")
  id("aktual.convention.compose")
  id("aktual.convention.db-test")
}

kotlin {
  // The compose plugin only gives iOS tests the resources that main depends on
  iosMainDependencies {
    implementation(project(":aktual-core:l10n"))
  }

  commonTestDependencies {
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(project(":aktual-about:ui"))
    implementation(project(":aktual-about:vm"))
    implementation(project(":aktual-account:ui"))
    implementation(project(":aktual-account:vm"))
    implementation(project(":aktual-apilog:ui"))
    implementation(project(":aktual-apilog:vm"))
    implementation(project(":aktual-app:di"))
    implementation(project(":aktual-app:nav"))
    implementation(project(":aktual-budget:accounts:ui"))
    implementation(project(":aktual-budget:accounts:vm"))
    implementation(project(":aktual-budget:apikeys:ui"))
    implementation(project(":aktual-budget:apikeys:vm"))
    implementation(project(":aktual-budget:banksync:ui"))
    implementation(project(":aktual-budget:banksync:vm"))
    implementation(project(":aktual-budget:budgeting:ui"))
    implementation(project(":aktual-budget:budgeting:vm"))
    implementation(project(":aktual-budget:home:ui"))
    implementation(project(":aktual-budget:home:vm"))
    implementation(project(":aktual-budget:list:ui"))
    implementation(project(":aktual-budget:list:vm"))
    implementation(project(":aktual-budget:model"))
    implementation(project(":aktual-budget:navrail:ui"))
    implementation(project(":aktual-budget:navrail:vm"))
    implementation(project(":aktual-budget:payees:ui"))
    implementation(project(":aktual-budget:payees:vm"))
    implementation(project(":aktual-budget:reports:ui"))
    implementation(project(":aktual-budget:reports:vm"))
    implementation(project(":aktual-budget:rules:ui"))
    implementation(project(":aktual-budget:rules:vm"))
    implementation(project(":aktual-budget:schedules:ui"))
    implementation(project(":aktual-budget:schedules:vm"))
    implementation(project(":aktual-budget:sync:vm"))
    implementation(project(":aktual-budget:tags:ui"))
    implementation(project(":aktual-budget:tags:vm"))
    implementation(project(":aktual-budget:transactions:ui"))
    implementation(project(":aktual-budget:transactions:vm"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:model"))
    implementation(project(":aktual-crashes:ui"))
    implementation(project(":aktual-crashes:vm"))
    implementation(project(":aktual-di:bindings"))
    implementation(project(":aktual-metrics:ui"))
    implementation(project(":aktual-metrics:vm"))
    implementation(project(":aktual-prefs:ui"))
    implementation(project(":aktual-prefs:vm"))
    implementation(project(":aktual-test"))
    implementation(project(":aktual-updates:vm"))
    implementation(project(":aktual-users:ui"))
    implementation(project(":aktual-users:vm"))
  }

  desktopTestDependencies {
    implementation(project(":aktual-app:desktop"))
    implementation(project(":aktual-core:jvm"))
  }

  iosTestDependencies {
    implementation(project(":aktual-app:ios"))
    implementation(project(":aktual-core:ios"))
  }

  androidHostTestDependencies {
    implementation(libs.metrox.android)
    implementation(project(":aktual-app:android"))
    implementation(project(":aktual-core:android"))
  }
}
