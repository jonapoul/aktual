pluginManagement {
  repositories {
    mavenLocal { content { includeVersionByRegex(".*", ".*", ".*-LOCAL") } }
    google {
      mavenContent {
        includeGroupByRegex(".*android.*")
        includeGroupByRegex(".*google.*")
      }
    }
    // Google's copy of Maven Central, which doesn't rate-limit CI runners like Central does. Look
    // up plugin markers here too: the plugin portal redirects ones published to Central over there
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    // The mirror and the plugin portal cover every plugin marker, so don't look them up on Central
    mavenCentral {
      mavenContent { excludeModuleByRegex(".*", ".*\\.gradle\\.plugin") }
    }
    gradlePluginPortal()
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
      mavenContent { snapshotsOnly() }
    }
  }
}

dependencyResolutionManagement {
  repositories {
    mavenLocal { content { includeVersionByRegex(".*", ".*", ".*-LOCAL") } }
    google {
      mavenContent {
        includeGroupByRegex(".*android.*")
        includeGroupByRegex(".*google.*")
      }
    }
    // Google's copy of Maven Central, which doesn't rate-limit CI runners like Central does. Look
    // up plugin markers here too: the plugin portal redirects ones published to Central over there
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    // The mirror and the plugin portal cover every plugin marker, so don't look them up on Central
    mavenCentral {
      mavenContent { excludeModuleByRegex(".*", ".*\\.gradle\\.plugin") }
    }
    gradlePluginPortal()
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
      mavenContent { snapshotsOnly() }
    }
  }
}
