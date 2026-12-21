// The device tests of libmpv-kmp-compose: its android-device-test folder compiles into one test APK,
// against the staged artifacts.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.compiler)
}

val libmpvKmpVersion = providers.gradleProperty("libmpvKmpVersion").get()
val module = rootProject.layout.projectDirectory.dir("../../libmpv-kmp-compose")

kotlin {
    android {
        namespace = "io.github.yuroyami.libmpv.compose.devicetests"
        testNamespace = "io.github.yuroyami.libmpv.compose.test"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        // 24, as libmpv-kmp-compose: KiteCanvas's Compose surface starts there.
        minSdk = 24
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        commonTest {
            dependencies {
                implementation("io.github.yuroyami:libmpv-kmp-compose:$libmpvKmpVersion")
                // The tests use Mpv and MpvOptions directly, so they do not rely on the compose module exporting them.
                implementation("io.github.yuroyami:libmpv-kmp-view:$libmpvKmpVersion")
                implementation("io.github.yuroyami:libmpv-kmp:$libmpvKmpVersion")
                implementation(kotlin("test"))
            }
        }
        getByName("androidDeviceTest") {
            kotlin.srcDir(module.dir("android-device-test/kotlin"))
            dependencies {
                implementation(libs.androidx.test.core)
                implementation(libs.androidx.test.runner)
                implementation(libs.androidx.test.ext.junit)
                implementation(libs.androidx.activity.compose)
                implementation(libs.compose.foundation)
                // Declares ComponentActivity in the test APK's manifest, so ActivityScenario can start it.
                implementation(libs.compose.ui.test.manifest)
            }
        }
    }
}
