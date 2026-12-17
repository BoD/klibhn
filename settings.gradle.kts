rootProject.name = "klibhn-root"

pluginManagement {
  repositories {
    mavenCentral()
    gradlePluginPortal()
    maven("https://central.sonatype.com/repository/maven-snapshots/")
  }
}

dependencyResolutionManagement {
  @Suppress("UnstableApiUsage")
  repositories {
    mavenLocal()
    mavenCentral()
    google()
    maven("https://central.sonatype.com/repository/maven-snapshots/")
  }
}

plugins {
  // See https://splitties.github.io/refreshVersions/
  id("de.fayard.refreshVersions").version("0.60.6")
}

include(":library")
project(":library").name = "klibhn"

// Include all the sample modules from the "samples" directory
file("samples").listFiles()!!.forEach { dir ->
  include(dir.name)
  project(":${dir.name}").apply {
    projectDir = dir
    name = dir.name
  }
}
