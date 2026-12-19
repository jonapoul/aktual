plugins { id("aktual.module.android") }

dependencies {
  api(libs.androidx.test.core)
  implementation(project(":aktual-test"))
}
