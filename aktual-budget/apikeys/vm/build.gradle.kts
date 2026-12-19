plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(project(":aktual-api"))
    api(project(":aktual-budget:utils"))
    api(project(":aktual-core:utils"))
  }
}
