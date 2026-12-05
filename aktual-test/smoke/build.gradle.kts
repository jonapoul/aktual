plugins {
  id("aktual.module.kotlin")
  id("aktual.convention.db-test")
}

kotlin {
  commonTestDependencies {
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(project(":aktual-about:vm"))
    implementation(project(":aktual-account:vm"))
    implementation(project(":aktual-app:di"))
    implementation(project(":aktual-app:nav"))
    implementation(project(":aktual-budget:accounts:vm"))
    implementation(project(":aktual-budget:apikeys:vm"))
    implementation(project(":aktual-budget:banksync:vm"))
    implementation(project(":aktual-budget:budgeting:vm"))
    implementation(project(":aktual-budget:home:vm"))
    implementation(project(":aktual-budget:list:vm"))
    implementation(project(":aktual-budget:model"))
    implementation(project(":aktual-budget:payees:vm"))
    implementation(project(":aktual-budget:reports:vm"))
    implementation(project(":aktual-budget:rules:vm"))
    implementation(project(":aktual-budget:schedules:vm"))
    implementation(project(":aktual-budget:sync:vm"))
    implementation(project(":aktual-budget:tags:vm"))
    implementation(project(":aktual-budget:transactions:vm"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:model"))
    implementation(project(":aktual-crashes:vm"))
    implementation(project(":aktual-di:bindings"))
    implementation(project(":aktual-metrics:vm"))
    implementation(project(":aktual-prefs:vm"))
    implementation(project(":aktual-test"))
    implementation(project(":aktual-updates:vm"))
    implementation(project(":aktual-users:vm"))
  }

  desktopTestDependencies {
    implementation(project(":aktual-app:desktop"))
    implementation(project(":aktual-core:jvm"))
  }

  androidHostTestDependencies {
    implementation(libs.metrox.android)
    implementation(project(":aktual-app:android"))
    implementation(project(":aktual-core:android"))
  }
}
