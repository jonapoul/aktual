@file:Suppress("UnstableApiUsage")

import atlas.core.LinkStyle.Dashed
import atlas.core.LinkStyle.Solid
import atlas.d2.ArrowType.Arrow
import atlas.d2.Direction.Down
import atlas.d2.ElkAlgorithm.Layered
import atlas.d2.FileFormat.Svg
import atlas.d2.Theme.DarkFlagshipTerrastruct
import com.github.burrunan.s3cache.AwsS3BuildCache
import kotlinx.kover.gradle.plugin.dsl.AggregationType
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit
import kotlinx.kover.gradle.plugin.dsl.GroupingEntityType

rootProject.name = "aktual"

apply(from = "gradle/repositories.gradle.kts")

pluginManagement {
  includeBuild("build-logic")

  repositories {
    mavenLocal { content { includeVersionByRegex(".*", ".*", ".*-LOCAL") } }
    google {
      mavenContent {
        includeGroupByRegex(".*android.*")
        includeGroupByRegex(".*google.*")
      }
    }
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    gradlePluginPortal()
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
      mavenContent { snapshotsOnly() }
    }
  }
}

plugins {
  id("com.android.application") version "9.5.3" apply false
  id("com.android.kotlin.multiplatform.library") version "9.5.3" apply false
  id("dev.jonpoulton.blueprint") version "2.4.2" apply false
  id("org.jetbrains.kotlin.jvm") version "2.5.0" apply false
  id("org.jetbrains.kotlin.multiplatform") version "2.5.0" apply false

  id("com.autonomousapps.build-health") version "3.21.0"
  id("com.github.burrunan.s3-build-cache") version "1.9.12"
  id("com.gradle.develocity") version "4.6.2"
  id("dev.jonpoulton.atlas") version "0.9.0"
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
  id("org.jetbrains.kotlinx.kover.aggregation") version "0.9.11"
}

enableFeaturePreview("STABLE_CONFIGURATION_CACHE")

val url = providers.environmentVariable("S3_BUILD_CACHE_ENDPOINT").filter(String::isNotBlank)
val cacheBucket = providers.environmentVariable("S3_BUILD_CACHE_BUCKET").filter(String::isNotBlank)

if (url.isPresent && cacheBucket.isPresent) {
  logger.lifecycle("Remote caching enabled")
  buildCache.remote<AwsS3BuildCache> {
    endpoint = url.get()
    bucket = cacheBucket.get()
    region = "auto"
    forcePathStyle = true
    isReducedRedundancy = false
    isPush = true
  }
} else {
  logger.warn("Remote caching disabled!")
}

val isGithubActions = providers.environmentVariable("GITHUB_ACTIONS").isPresent

develocity.buildScan {
  if (isGithubActions) {
    termsOfUseUrl = "https://gradle.com/help/legal-terms-of-use"
    termsOfUseAgree = "yes"
  } else if (!gradle.startParameter.isBuildScan) {
    publishing.onlyIf { it.isAuthenticated }
  }

  uploadInBackground = false
}

kover {
  enableCoverage()

  reports {
    excludedClasses.addAll("*Application*", "*Preview*Kt*")
    excludedProjects.addAll(":aktual-core:l10n", ":aktual-core:ui")
    excludesAnnotatedBy.addAll(
      "aktual.core.ui.DesktopPreview",
      "aktual.core.ui.LandscapePreview",
      "aktual.core.ui.PortraitPreview",
      "aktual.core.ui.TabletPreview",
      "androidx.compose.runtime.Composable",
      "androidx.compose.ui.tooling.preview.Preview",
      "dev.zacsweers.metro.BindingContainer",
      "javax.annotation.processing.Generated",
    )

    verify.rule {
      groupBy = GroupingEntityType.APPLICATION

      bound {
        minValue = 35
        maxValue = 100
        coverageUnits = CoverageUnit.INSTRUCTION
        aggregationForGroup = AggregationType.COVERED_PERCENTAGE
      }
    }
  }
}

atlas {
  checkOutputs = false
  ignoredConfigs = setOf("debug", "kover", "test", "classpath", "detekt")

  pathTransforms { remove(":aktual-") }

  projectTypes {
    hasPluginId("ViewModel", "aktual.module.viewmodel", "#914141") // pink
    hasPluginId("UI", "aktual.module.compose", "#6b6b01") // yellow
    hasPluginId("Kotlin", "aktual.module.kotlin", "#160185") // indigo
    pathContains("App", ":aktual-app:", "#7a0101") // red
    hasPluginId("Android", "aktual.module.android", "#0a8501") // violet
    hasPluginId("iOS", "aktual.module.ios", "#006470") // teal
    hasPluginId("JVM", "aktual.module.jvm", "#2f015c") // violet
    other(color = "#808080") // grey
  }

  linkTypes {
    "commonMainApi"(style = Solid, displayName = "api")
    "commonMainImplementation"(style = Dashed, color = "aqua", displayName = "implementation")
    "iosMainApi"(style = Solid, color = "orange", displayName = "iOS api")
    "iosMainImplementation"(style = Dashed, color = "orange", displayName = "iOS implementation")
  }

  d2 {
    animateLinks = true
    center = true
    direction = Down
    fileFormat = Svg
    pad = 3
    sketch = false
    theme = DarkFlagshipTerrastruct

    layoutEngine {
      elk {
        algorithm = Layered
        edgeEdgeBetweenLayers = 20
        edgeEdge = 5
      }
    }

    rootStyle {
      fill = "#00000A"
    }

    globalProps {
      arrowType = Arrow
      fillArrowHeads = true
      fontSize = 25
    }
  }
}

include(
  ":aktual-about:components",
  ":aktual-about:data",
  ":aktual-about:model",
  ":aktual-about:ui",
  ":aktual-about:vm",
  ":aktual-account:components",
  ":aktual-account:ui",
  ":aktual-account:vm",
  ":aktual-api",
  ":aktual-api:impl",
  ":aktual-apilog",
  ":aktual-apilog:capture",
  ":aktual-apilog:impl",
  ":aktual-apilog:ui",
  ":aktual-apilog:vm",
  ":aktual-app:android",
  ":aktual-app:desktop",
  ":aktual-app:di",
  ":aktual-app:ios",
  ":aktual-app:nav",
  ":aktual-app:ui-app",
  ":aktual-app:ui-budget",
  ":aktual-budget:accounts",
  ":aktual-budget:accounts:components",
  ":aktual-budget:accounts:impl",
  ":aktual-budget:accounts:ui",
  ":aktual-budget:accounts:vm",
  ":aktual-budget:apikeys:ui",
  ":aktual-budget:apikeys:vm",
  ":aktual-budget:banksync",
  ":aktual-budget:banksync:components",
  ":aktual-budget:banksync:impl",
  ":aktual-budget:banksync:ui",
  ":aktual-budget:banksync:vm",
  ":aktual-budget:budgeting",
  ":aktual-budget:budgeting:impl",
  ":aktual-budget:budgeting:ui",
  ":aktual-budget:budgeting:vm",
  ":aktual-budget:data:db",
  ":aktual-budget:data:encryption",
  ":aktual-budget:data:impl",
  ":aktual-budget:data:proto",
  ":aktual-budget:demo",
  ":aktual-budget:demo:impl",
  ":aktual-budget:formula",
  ":aktual-budget:home:ui",
  ":aktual-budget:home:vm",
  ":aktual-budget:list:ui",
  ":aktual-budget:list:vm",
  ":aktual-budget:model",
  ":aktual-budget:navrail:ui",
  ":aktual-budget:navrail:vm",
  ":aktual-budget:payees",
  ":aktual-budget:payees:impl",
  ":aktual-budget:payees:ui",
  ":aktual-budget:payees:vm",
  ":aktual-budget:reports",
  ":aktual-budget:reports:components",
  ":aktual-budget:reports:ui",
  ":aktual-budget:reports:vm",
  ":aktual-budget:rules",
  ":aktual-budget:rules:components",
  ":aktual-budget:rules:impl",
  ":aktual-budget:rules:ui",
  ":aktual-budget:rules:vm",
  ":aktual-budget:schedules",
  ":aktual-budget:schedules:components",
  ":aktual-budget:schedules:impl",
  ":aktual-budget:schedules:ui",
  ":aktual-budget:schedules:vm",
  ":aktual-budget:sync",
  ":aktual-budget:sync:components",
  ":aktual-budget:sync:vm",
  ":aktual-budget:tags",
  ":aktual-budget:tags:impl",
  ":aktual-budget:tags:ui",
  ":aktual-budget:tags:vm",
  ":aktual-budget:transactions",
  ":aktual-budget:transactions:impl",
  ":aktual-budget:transactions:model",
  ":aktual-budget:transactions:ui",
  ":aktual-budget:transactions:vm",
  ":aktual-budget:utils",
  ":aktual-core:android",
  ":aktual-core:icons",
  ":aktual-core:ios",
  ":aktual-core:jvm",
  ":aktual-core:l10n",
  ":aktual-core:model",
  ":aktual-core:nav",
  ":aktual-core:tls",
  ":aktual-core:ui",
  ":aktual-core:utils",
  ":aktual-crashes:data",
  ":aktual-crashes:dialog",
  ":aktual-crashes:ui",
  ":aktual-crashes:vm",
  ":aktual-di:bindings",
  ":aktual-di:core",
  ":aktual-di:runlevel",
  ":aktual-di:runlevel:impl",
  ":aktual-logging",
  ":aktual-logging:format",
  ":aktual-logging:impl",
  ":aktual-metrics:ui",
  ":aktual-metrics:vm",
  ":aktual-prefs",
  ":aktual-prefs:budget",
  ":aktual-prefs:components",
  ":aktual-prefs:impl",
  ":aktual-prefs:ui",
  ":aktual-prefs:vm",
  ":aktual-test",
  ":aktual-test:android",
  ":aktual-test:api",
  ":aktual-test:compose",
  ":aktual-test:readme",
  ":aktual-test:smoke",
  ":aktual-theme",
  ":aktual-theme:impl",
  ":aktual-theme:model",
  ":aktual-updates",
  ":aktual-updates:impl",
  ":aktual-updates:vm",
  ":aktual-users",
  ":aktual-users:impl",
  ":aktual-users:ui",
  ":aktual-users:vm",
  ":detekt-rules",
  ":github-api",
  ":github-api:impl",
  ":openstreetmap-api",
  ":openstreetmap-api:impl",
)
