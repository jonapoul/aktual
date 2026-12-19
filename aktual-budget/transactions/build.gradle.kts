plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:rules"))
    api(project(":aktual-budget:transactions:model"))
    compileOnly(libs.androidx.compose.annotation)
    implementation(libs.kotlinx.immutable)
  }
}
