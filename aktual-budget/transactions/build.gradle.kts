plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.androidx.compose.annotation)
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.json)
    api(project(":aktual-budget:data:db"))
    api(project(":aktual-budget:rules"))
    api(project(":aktual-budget:transactions:model"))
    implementation(libs.kotlinx.immutable)
  }
}
