package aktual.gradle.dsl

import org.gradle.api.Project

// Both iOS targets compile the same sources, so one is enough to check them. Works on Linux
internal fun Project.registerCompileIos() {
  tasks.register("compileIos") { t ->
    t.dependsOn(tasks.matching { it.name in IOS_COMPILE_TASKS })
  }
}

private val IOS_COMPILE_TASKS = setOf("compileKotlinIosArm64", "compileTestKotlinIosArm64")
