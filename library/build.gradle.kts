import com.gradleup.librarian.gradle.Librarian
import kotlinx.library.watchdog.ExplicitApiRequirement
import kotlinx.library.watchdog.WatchdogSeverity

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.kotlin.apiWatchdog)
}

kotlin {
  jvm()

  macosArm64()

  compilerOptions {
    optIn.add("org.jraf.klibhn.InternalKLibHnApi")
  }

  sourceSets {
    commonMain {
      dependencies {
        // Ktor
        implementation(libs.ktor.client.core)
        implementation(libs.ktor.client.logging)

        // Regex
        implementation(libs.klibregexdsl)
      }
    }

    commonTest {
      dependencies {
        implementation(kotlin("test"))
        implementation(libs.kotlinx.io.core)
      }
    }

    jvmMain {
      dependencies {
        // Ktor OkHttp
        implementation(libs.ktor.client.okhttp)
      }
    }

    jvmTest {
      dependencies {
        implementation(kotlin("test"))
        implementation(libs.konsist)
      }
    }

    macosArm64Main {
      dependencies {
        // Ktor curl
        implementation(libs.ktor.client.curl)
      }
    }
  }
}

apiWatchdog {
  explicitApiRequirement = ExplicitApiRequirement.SKIP

  undocumentedPublicApi = WatchdogSeverity.NONE

  javaInterop {
    enabled = false
  }
}

Librarian.module(project)
