@file:Suppress("UnstableApiUsage")

import aktual.gradle.ConventionLicensee.Companion.LICENSEE_REPORT_ASSET_NAME
import aktual.gradle.ExportMinSdkTask
import aktual.gradle.dsl.commonConfigure
import aktual.gradle.fromProperties
import aktual.gradle.gitVersionCode
import aktual.gradle.gitVersionDate
import blueprint.core.getOptional
import blueprint.core.intProperty
import blueprint.core.javaVersion
import blueprint.core.localProperties
import com.android.build.api.variant.HostTestBuilder.Companion.UNIT_TEST_TYPE

plugins {
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.agp.app)
  alias(libs.plugins.manifestLock)
  alias(libs.plugins.androidCacheFix)
  id("aktual.convention.compose")
  id("aktual.convention.kotlin")
  id("aktual.convention.style")
  id("aktual.convention.test")
}

// Only the CI job that builds the ci APK sets this, so other builds and the manifest lock skip it
val hasCiBuildType = providers.gradleProperty("aktual.android.ciBuildType").isPresent

// Local builds share a version code, so any of them can be installed over another. Reading git
// only on CI also stops each local commit invalidating the configuration cache
val isCi = providers.environmentVariable("CI")
val appVersionCode = isCi.flatMap { gitVersionCode() }.orElse(1)
val appVersionName = isCi.flatMap { gitVersionDate() }.orElse("dev")

android {
  namespace = "aktual.app.android"
  compileSdk { fromProperties(providers) }

  defaultConfig {
    applicationId = "dev.jonpoulton.aktual.app"
    minSdk = providers.intProperty(key = "aktual.android.minSdk").get()
    targetSdk = providers.intProperty(key = "aktual.android.targetSdk").get()
    versionCode = appVersionCode.get()
    versionName = appVersionName.get()
    base.archivesName = "$applicationId-$versionName"
    testInstrumentationRunnerArguments["disableAnalytics"] = "true"
  }

  val version = javaVersion()
  compileOptions.apply {
    sourceCompatibility = version.get()
    targetCompatibility = version.get()
    isCoreLibraryDesugaringEnabled = true
  }

  lint.commonConfigure(project)

  packaging {
    resources.excludes += setOf("**/native/Windows/**", "**/native/Mac/**")

    jniLibs { useLegacyPackaging = true }
  }

  buildFeatures {
    buildConfig = true
    compose = true
    resValues = true

    // Disable useless build steps
    aidl = false
    prefab = false
    shaders = false
    viewBinding = false
  }

  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      isReturnDefaultValues = true
    }
  }

  signingConfigs {
    register("release") {
      with(localProperties()) {
        storeFile =
          getOptional("aktual.keyFile")?.let {
            rootProject.isolated.projectDirectory.file(it).asFile
          }
        storePassword = getOptional("aktual.keyFilePassword")
        keyAlias = getOptional("aktual.keyAlias")
        keyPassword = getOptional("aktual.keyPassword")
      }
    }
  }

  buildTypes {
    debug {
      applicationIdSuffix = ".dev"
      versionNameSuffix = "-debug"
      signingConfig = signingConfigs.findByName("debug")
      isMinifyEnabled = false
    }

    // Debug build without LeakCanary, installable alongside dev and release
    if (hasCiBuildType) {
      register("ci") {
        initWith(getByName("debug"))
        applicationIdSuffix = ".ci"
        versionNameSuffix = "-ci"
        matchingFallbacks += "debug"
        signingConfigs
          .getByName("release")
          .takeIf { it.storeFile != null }
          ?.let { signingConfig = it }
      }
    }

    release {
      signingConfig = signingConfigs.findByName("release")
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        projectDir.resolve("proguard-rules.pro"),
        layout.projectDirectory.file("../common-rules.pro"),
      )
    }
  }

  manifestLock {
    failOnLockChange = true
    content {
      sdkVersion = true
      configurations = true
      permissions = true
      features = true
      libraries = true
      nativeLibraries = true
      exports = true
    }
  }
}

androidComponents {
  // disable instrumented tests if the relevant folder doesn't exist
  beforeVariants { variant ->
    variant.enableAndroidTest =
      variant.enableAndroidTest && projectDir.resolve("src/androidTest").exists()

    // Android Studio's Compose Preview needs unit tests enabled on every variant
    variant.hostTests[UNIT_TEST_TYPE]?.enable = true
  }

  // Every CI build shares a version code, so any of them can be installed over another
  onVariants(selector().withBuildType("ci")) { variant ->
    variant.outputs.forEach { output -> output.versionCode.set(1) }
  }

  onVariants(selector().withBuildType("release")) { variant ->
    variant.packaging.resources.excludes.add("META-INF/*")
    variant.outputs.forEach { output ->
      output.outputFileName =
        output.versionName.map { version -> "aktual.$version.${variant.buildType}.apk" }
    }
  }
}

licensee {
  bundleAndroidAsset = true
  androidAssetReportPath = LICENSEE_REPORT_ASSET_NAME
}

dependencies {
  implementation(project(":aktual-app:di"))
  implementation(project(":aktual-app:nav"))
  implementation(project(":aktual-app:ui-app"))
  implementation(project(":aktual-app:ui-budget"))
  implementation(project(":aktual-core:android"))
  implementation(project(":aktual-logging"))
  implementation(project(":aktual-logging:impl"))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.activity.core)
  implementation(libs.androidx.activity.ktx)
  implementation(libs.androidx.annotation)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.compose.annotation)
  implementation(libs.androidx.core)
  implementation(libs.androidx.datastore.core)
  implementation(libs.androidx.datastore.prefsCore)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel)
  implementation(libs.androidx.lifecycle.viewmodel.savedstate)
  implementation(libs.androidx.splash)
  implementation(libs.compose.foundation)
  implementation(libs.compose.resources)
  implementation(libs.compose.runtime)
  implementation(libs.compose.ui)
  implementation(libs.compose.uiGraphics)
  implementation(libs.haze.core)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.ktor.core)
  implementation(libs.logcat)
  implementation(libs.material)
  implementation(libs.metrox.android)
  implementation(libs.metrox.viewmodel.compose)
  implementation(libs.okio)
  implementation(libs.sqldelight.runtime)
  debugRuntimeOnly(libs.leakcanary)
  testImplementation(project(":aktual-test"))
  testImplementation(kotlin("test-junit"))
  coreLibraryDesugaring(libs.android.desugaring)
}

val readme = rootProject.isolated.projectDirectory.file("README.md")
val exportMinSdk =
  tasks.register("exportMinSdk", ExportMinSdkTask::class) {
    minSdk = providers.intProperty(key = "aktual.android.minSdk")
    readmeFile = readme
    outputFile = readme
  }

tasks.named("preBuild").configure { dependsOn(exportMinSdk) }
