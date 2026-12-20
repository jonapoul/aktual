plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    // UI modules - needed so Metro discovers @ContributesIntoSet nav entry contributors
    api(project(":aktual-about:ui"))
    api(project(":aktual-account:ui"))
    api(project(":aktual-apilog:ui"))
    api(project(":aktual-budget:list:ui"))
    api(project(":aktual-budget:sync:components"))
    api(project(":aktual-crashes:ui"))
    api(project(":aktual-metrics:ui"))
    api(project(":aktual-prefs:ui"))
    api(project(":aktual-users:ui"))
  }
}
