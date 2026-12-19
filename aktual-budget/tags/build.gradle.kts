plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.compose.uiGraphics)
    api(libs.kotlinx.immutable)
    api(project(":aktual-budget:data:db"))
    compileOnly(libs.compose.runtime)
  }
}
