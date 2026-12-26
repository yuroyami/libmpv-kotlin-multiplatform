// A Kotlin Multiplatform project that uses the staged artifacts on the JVM, macOS, iOS and Android.
// scripts/check-consumers.sh stages the artifacts and runs it.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "consumer-kmp"

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
    repositories {
        // The libmpv-kotlin-multiplatform artifacts come only from the staged copy of this checkout.
        exclusiveContent {
            forRepository {
                maven { url = uri(rootDir.resolve("../../../build/verification-maven")) }
            }
            filter { includeModuleByRegex("io\\.github\\.yuroyami", "libmpv-kmp.*") }
        }
        google()
        mavenCentral()
    }
}
