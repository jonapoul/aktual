@file:Suppress("UnstableApiUsage")

import aktual.gradle.GenerateApiResponsesTask

plugins { id("aktual.module.kotlin") }

kotlin {
  commonMainDependencies {
    api(libs.burst)
    api(libs.burstCoroutines)
    api(libs.kotlinx.serialization.json)
    api(libs.ktor.core)
    api(libs.ktor.test)
    api(project(":aktual-api"))
    implementation(libs.jetbrains.annotations)
    implementation(project(":aktual-api:impl"))
    implementation(project(":aktual-test"))
  }
}

val generateApiResponses =
  tasks.register("generateApiResponses", GenerateApiResponsesTask::class) {
    apiDir = rootProject.isolated.projectDirectory.dir("api")
    packageName = "aktual.test"
    outputDir = layout.buildDirectory.dir("generated/sources/apiResponses")
  }

kotlin.sourceSets.commonMain {
  kotlin.srcDir(generateApiResponses.flatMap { it.outputDir })
}
