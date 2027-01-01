import java.security.MessageDigest

plugins {
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.chaquopy)
}

android {
    namespace = "com.suna.resolver"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    defaultConfig {
        minSdk = 26
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64") }
    }
    compileOptions {
        val javaVersion = JavaVersion.toVersion(libs.versions.jvm.get())
        sourceCompatibility = javaVersion
        targetCompatibility = javaVersion
    }
}

val wheel = configurations.create("ytDlpWheel") {
    isCanBeConsumed = false
    isTransitive = false
}
dependencies {
    implementation(libs.coroutines)
    add(wheel.name, "org.yt-dlp:yt_dlp:2026.12.12@whl")
}

val pythonSource = layout.buildDirectory.dir("generated/yt-dlp")
val unpackWheel = tasks.register<Sync>("unpackYouTubeResolver") {
    inputs.files(wheel)
    val expected = "76b13e5485f34841bf10807be1103bb9d8e0551c0aef9aedbfd0e8eb69d9d974"
    inputs.property("sha256", expected)
    from(wheel.elements.map { files ->
        val archive = files.single().asFile
        val hash = MessageDigest.getInstance("SHA-256").digest(archive.readBytes())
        check(hash.joinToString("") { "%02x".format(it) } == expected) { "Unexpected yt-dlp wheel" }
        zipTree(archive)
    })
    include("yt_dlp/**", "*.dist-info/licenses/**")
    into(pythonSource)
}

chaquopy {
    defaultConfig {
        // Python 3.11 supports all four ABIs. No Python installation is required on the build host.
        version = "3.11"
        pyc { src = false }
    }
    sourceSets.getByName("main").srcDir(pythonSource)
}

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("PythonSources") }.configureEach {
    dependsOn(unpackWheel)
}

// Chaquopy 17.2 writes its JNI keep rules during configuration. A clean in the same
// invocation deletes that file before AGP consumes it. Restore the plugin's exact copy.
val prepareRuntimeRules = tasks.register("prepareRuntimeRules") {
    val directory = layout.buildDirectory.dir("python")
    inputs.property("chaquopy", libs.plugins.chaquopy.get().version.requiredVersion)
    outputs.file(directory.map { it.file("proguard-rules.pro") })
    doLast { com.chaquo.python.extractResource("proguard-rules.pro", directory.get().asFile) }
}
tasks.named("preBuild") { dependsOn(prepareRuntimeRules) }
