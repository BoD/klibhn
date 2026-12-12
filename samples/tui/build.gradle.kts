
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.compose)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.sqldelight)
}

kotlin {
  jvm {
    compilerOptions {
      jvmTarget.set(JvmTarget.JVM_25)
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    binaries {
      executable {
        mainClass.set("MainKt")
      }
    }
  }

  macosArm64 {
    binaries {
      executable()
    }
  }

  sourceSets {
    commonMain {
      dependencies {
        implementation(project(":klibhn"))
        implementation(libs.klibnanolog)
        implementation(libs.mosaic.runtime)
        implementation(libs.mosaic.tty)
        implementation(libs.jetbrains.androidx.lifecycle.viewmodelCompose)
        implementation(libs.kotlinx.datetime)
        implementation(libs.kotlinx.io.core)
        implementation(libs.sqldelight.runtime)
        implementation(libs.sqldelight.coroutines)
        implementation(libs.kotlinEnvVar)
        implementation(libs.klibregexdsl)
      }
    }

    jvmMain {
      dependencies {
        implementation(libs.logback)
        implementation(libs.sqldelight.sqliteDriver)
        implementation(libs.syllabreak)
      }
    }

    nativeMain {
      dependencies {
        implementation(libs.sqldelight.nativeDriver)
      }
    }
  }
}

// Workaround for `installJvmDist` failing with "Entry lib/lifecycle-runtime-desktop-2.11.0.jar is a duplicate but no duplicate handling
// strategy has been set".
// The reason we need this is because `org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose-desktop` (a dependency of mosaic)
// depends on both `org.jetbrains.androidx.lifecycle:lifecycle-runtime-desktop` and `androidx.lifecycle:lifecycle-runtime-desktop`
// which produce jars with the same name ¯\_(ツ)_/¯
tasks.withType<AbstractCopyTask>().configureEach {
  eachFile {
    if (
      file.path.contains("/org.jetbrains.androidx.lifecycle/") &&
      name.endsWith(".jar")
    ) {
      exclude()
    }
  }
}

sqldelight {
  databases {
    register("HnDatabase") {
      srcDirs("src/commonMain/sqldelight/hn")
      packageName.set("org.jraf.hntui.data.storage.db.hn")
      schemaOutputDirectory.set(file("src/commonMain/sqldelight/hn/databases"))
    }
  }
}

val dockerImage = providers.environmentVariable("dockerImage")
val dockerPlatform = providers.environmentVariable("dockerPlatform")
val dockerContext = layout.buildDirectory.dir("dockerContext")

val dockerPrepareContext = tasks.register<Sync>("dockerPrepareContext") {
  dependsOn("installJvmDist")
  from("docker")
  from(layout.buildDirectory.dir("install/tui-jvm")) {
    into("tui-jvm")
  }
  into(dockerContext)
}

val dockerBuildImage = tasks.register<Exec>("dockerBuildImage") {
  group = "docker"
  description = "Builds the SSH TUI image. Override the tag with the `dockerImage` environment variable."
  dependsOn(dockerPrepareContext)

  val dockerfile = layout.projectDirectory.file("Dockerfile")
  commandLine(
    "docker", "build", "--pull",
    "--file", dockerfile.asFile.absolutePath,
    "--tag", dockerImage.getOrElse("bodlulu/hn-tui"),
    "--platform", dockerPlatform.getOrElse("linux/x86_64"),
  )
  args(dockerContext.get().asFile.absolutePath)
}

tasks.register<Exec>("dockerPushImage") {
  group = "docker"
  description = "Builds and pushes the image specified by the `dockerImage` environment variable."
  dependsOn(dockerBuildImage)

  val image = dockerImage.getOrElse("bodlulu/hn-tui")
  commandLine("docker", "image", "push", image)
}

// `./gradlew generateCommonMainHnDatabaseSchema` to generate the database schema (results in `src/commonMain/sqldelight/hn/databases`)
// `./gradlew dockerPushImage` to build and push the docker image (override the tag with the `dockerImage` environment variable)
