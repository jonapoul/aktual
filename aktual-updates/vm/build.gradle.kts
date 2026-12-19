plugins { id("aktual.module.viewmodel") }

kotlin {
  commonMainDependencies {
    api(project(":aktual-updates"))
    implementation(project(":aktual-core:utils"))
  }
}
