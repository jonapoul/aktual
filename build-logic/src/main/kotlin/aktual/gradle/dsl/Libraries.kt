package aktual.gradle.dsl

import blueprint.core.get
import blueprint.core.libs
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.provider.Provider

val Project.testLibraries: List<Provider<MinimalExternalModuleDependency>>
  get() =
    listOf(
        "assertk",
        "burst",
        "burstCoroutines",
        "jetbrains.annotations",
        "kotlinx.coroutines.test",
        "turbine",
      )
      .map(libs::get)

// No iOS artifacts, so tests using these go in jvmSharedTest
val Project.jvmTestLibraries: List<Provider<MinimalExternalModuleDependency>>
  get() = listOf("mockk").map(libs::get)

val Project.androidTestLibraries: List<Provider<MinimalExternalModuleDependency>>
  get() =
    listOf(
        "androidx.test.arch",
        "androidx.test.core",
        "androidx.test.junit",
        "androidx.test.runner",
        "robolectric",
      )
      .map(libs::get)

val Project.composeLibraries: List<Provider<MinimalExternalModuleDependency>>
  get() =
    listOf(
        "androidx.lifecycle.runtime.compose",
        "androidx.lifecycle.viewmodel.compose",
        "compose.foundation",
        "compose.material3",
        "compose.resources",
        "compose.ui",
        "compose.uiToolingPreview",
        "compose.uiUtil",
        "kotlinx.immutable",
      )
      .map(libs::get)
