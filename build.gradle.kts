buildscript {
    // AGP's built-in Kotlin and the JVM core share the compiler pinned in the catalog.
    dependencies { classpath(libs.kotlin.gradle) }
}

plugins {
    alias(libs.plugins.android) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.chaquopy) apply false
    alias(libs.plugins.androidTest) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.ksp) apply false
}

tasks.register("verifyDebug") {
    group = "verification"
    description = "Run JVM suites and core coverage checks, lint the app and build both debug APKs."
    dependsOn(
        ":core:check",
        ":resolver:lintDebug",
        ":app:testDebugUnitTest",
        ":app:lintDebug",
        ":app:assembleDebug",
        ":app:assembleDebugAndroidTest",
    )
}

tasks.register("verifyRelease") {
    group = "verification"
    description = "Lint the release variant and produce the unsigned APK and Android App Bundle."
    dependsOn(":resolver:lintRelease", ":app:lintRelease", ":app:assembleRelease", ":app:bundleRelease")
}
