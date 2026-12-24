package aktual.gradle.dsl

import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

// Both iOS targets compile the same sources, so one is enough to check them. Works on Linux
internal fun Project.registerCompileIos() {
  tasks.register("compileIos") { t ->
    t.dependsOn(tasks.matching { it.name in IOS_COMPILE_TASKS })
  }
}

// By default a call that can't be linked only shows up as a crash when something makes it
internal fun KotlinMultiplatformExtension.reportUnlinkedIosCalls() {
  targets.withType(KotlinNativeTarget::class.java).configureEach { target ->
    target.binaries.configureEach { binary ->
      binary.freeCompilerArgs += "-Xpartial-linkage-loglevel=WARNING"
    }
  }
}

private val IOS_COMPILE_TASKS = setOf("compileKotlinIosArm64", "compileTestKotlinIosArm64")
