plugins {
    // Declared once at the root, so every project shares one classloader for Kotlin and AGP.
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
}

// -PlibmpvKmpGpl=true swaps in the GPL variant of the Android libraries, with the rule that docs/licensing.md gives to apps.
if (providers.gradleProperty("libmpvKmpGpl").orNull == "true") {
    val version = providers.gradleProperty("libmpvKmpVersion").get()
    subprojects {
        configurations.configureEach {
            resolutionStrategy.dependencySubstitution {
                substitute(module("io.github.yuroyami:libmpv-kmp-android-natives"))
                    .using(module("io.github.yuroyami:libmpv-kmp-android-natives-gpl:$version"))
            }
        }
    }
}
