plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

val libmpvKmpVersion = providers.gradleProperty("libmpvKmpVersion").get()

dependencies {
    implementation("io.github.yuroyami:libmpv-kmp:$libmpvKmpVersion")
    // -Pnatives=none leaves them out, to see the error of an app that forgot them.
    val natives = providers.gradleProperty("natives").get()
    if (natives != "none") runtimeOnly("io.github.yuroyami:libmpv-kmp-$natives-natives:$libmpvKmpVersion")
}

application { mainClass = "MainKt" }
