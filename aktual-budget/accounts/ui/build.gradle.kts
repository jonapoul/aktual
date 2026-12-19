plugins { id("aktual.module.compose") }

optIn(EXPERIMENTAL_MATERIAL_3)

kotlin {
  commonMainDependencies {
    api(libs.androidx.navigation3.runtime)
    api(project(":aktual-budget:accounts:vm"))
    api(project(":aktual-core:nav"))
    implementation(libs.metrox.viewmodel)
    implementation(project(":aktual-budget:accounts:components"))
    implementation(project(":aktual-core:icons"))
    implementation(project(":aktual-core:l10n"))
    implementation(project(":aktual-core:ui"))
  }

  desktopTestDependencies {
    implementation(project(":aktual-test:readme"))
  }
}
