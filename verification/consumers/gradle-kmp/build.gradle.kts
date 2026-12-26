plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

val libmpvKmpVersion = providers.gradleProperty("libmpvKmpVersion").get()

kotlin {
    jvm()
    macosArm64()
    iosArm64 { binaries.framework { baseName = "Consumer" } }
    iosSimulatorArm64()
    android {
        namespace = "io.github.yuroyami.libmpv.consumer"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        minSdk = 24
    }
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.yuroyami:libmpv-kmp:$libmpvKmpVersion")
            implementation("io.github.yuroyami:libmpv-kmp-view:$libmpvKmpVersion")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        jvmTest.dependencies {
            runtimeOnly("io.github.yuroyami:libmpv-kmp-${providers.gradleProperty("natives").get()}-natives:$libmpvKmpVersion")
        }
    }
}
