plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.androidx.navigation3.runtime)
    api(project(":aktual-budget:budgeting:vm"))
    api(project(":aktual-core:nav"))
    implementation(libs.kotlinx.datetime)
    implementation(libs.metrox.viewmodel)
    implementation(libs.shimmer)
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:ui"))
  }

  desktopTestDependencies {
    implementation(libs.kotlinx.datetime)
    implementation(project(":aktual-test:readme"))
  }
}
