pluginManagement {
  repositories {
    mavenLocal { content { includeVersionByRegex(".*", ".*", ".*-LOCAL") } }
    google {
      mavenContent {
        includeGroupByRegex(".*android.*")
        includeGroupByRegex(".*google.*")
      }
    }
    // Google's copy of Maven Central, which doesn't rate-limit CI runners like Central does
    // Plugin markers only exist on the plugin portal, so don't look them up on Central
    maven("https://maven-central.storage-download.googleapis.com/maven2/") {
      mavenContent { excludeModuleByRegex(".*", ".*\\.gradle\\.plugin") }
    }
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
    // Google's copy of Maven Central, which doesn't rate-limit CI runners like Central does
    // Plugin markers only exist on the plugin portal, so don't look them up on Central
    maven("https://maven-central.storage-download.googleapis.com/maven2/") {
      mavenContent { excludeModuleByRegex(".*", ".*\\.gradle\\.plugin") }
    }
    mavenCentral {
      mavenContent { excludeModuleByRegex(".*", ".*\\.gradle\\.plugin") }
    }
    gradlePluginPortal()
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
      mavenContent { snapshotsOnly() }
    }
  }
}
