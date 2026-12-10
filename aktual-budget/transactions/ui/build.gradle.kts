plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.compose.foundation)
    api(project(":aktual-budget:transactions:vm"))
    api(project(":aktual-core:nav"))
    api(project(":aktual-core:ui"))
    implementation(libs.androidx.paging.compose)
    implementation(libs.kotlinx.datetime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.shimmer)
    implementation(project(":aktual-budget:accounts:components"))
    implementation(project(":aktual-budget:banksync:components"))
    implementation(project(":aktual-budget:rules:components"))
    implementation(project(":aktual-budget:schedules:components"))
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
  }

  desktopTestDependencies {
    implementation(project(":aktual-test:readme"))
  }
}
