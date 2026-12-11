plugins {
  id("aktual.module.kotlin")
}

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.coroutines.core)
    api(project(":aktual-core:model"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(project(":aktual-di:core"))
  }

  commonTestDependencies {
    implementation(project(":aktual-test"))
  }
}
