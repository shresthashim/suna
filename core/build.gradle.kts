import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    val javaVersion = JavaVersion.toVersion(libs.versions.jvm.get())
    sourceCompatibility = javaVersion
    targetCompatibility = javaVersion
}

kotlin {
    compilerOptions.jvmTarget.set(libs.versions.jvm.map(JvmTarget::fromTarget))
}

dependencies {
    testImplementation(libs.junit)
}
