plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.suna.player"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    defaultConfig {
        applicationId = "com.suna.player"
        minSdk = 26
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 5
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Compress the multi-ABI runtime in the universal GitHub APK. Android extracts only
    // the native libraries for the device at install time.
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions {
        val javaVersion = JavaVersion.toVersion(libs.versions.jvm.get())
        sourceCompatibility = javaVersion
        targetCompatibility = javaVersion
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // Development certificate for internal checks only. Sign the GitHub APK outside Gradle.
        create("preview") {
            initWith(getByName("release"))
            versionNameSuffix = "-preview.1"
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
        create("benchmark") {
            initWith(getByName("release"))
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
        create("profile") {
            initWith(getByName("benchmark"))
            isShrinkResources = false
            isMinifyEnabled = false
        }
    }
    sourceSets.getByName("profile").manifest.srcFile("src/benchmark/AndroidManifest.xml")
    // The unminified collection APK must not consume a previous run's startup layout.
    sourceSets.getByName("main").baselineProfiles.directories.clear()
    buildTypes.filter { it.isMinifyEnabled }.forEach { type ->
        sourceSets.getByName(type.name).baselineProfiles.directories.add("src/main/baselineProfiles")
    }
    sourceSets.getByName("androidTest").assets.directories.add("schemas")
    testOptions { animationsDisabled = true }
    lint { abortOnError = true }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(project(":core"))
    implementation(project(":resolver"))

    implementation(libs.core)
    implementation(libs.activity)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.coroutines)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material)
    implementation(libs.media.player)
    implementation(libs.media.hls)
    implementation(libs.media.session)
    implementation(libs.media.ui)
    implementation(libs.media.compose)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    implementation(libs.profile)

    testImplementation(libs.junit)
    androidTestImplementation(libs.test.junit)
    androidTestImplementation(libs.test.room)
    // The test APK inherits the debug app's serialization core. Room's schema reader
    // uses the default typeParametersSerializers implementation introduced in 1.8.
    debugImplementation(platform(libs.test.serialization.bom))
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.test.compose)
}

// A device installation failure can leave an empty XML report even when AGP exits successfully.
tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach {
    val results = layout.buildDirectory.dir("outputs/androidTest-results/connected/debug")
    doLast {
        val reports = results.get().asFile.listFiles { file ->
            file.name.startsWith("TEST-") && file.extension == "xml"
        }.orEmpty()
        check(reports.isNotEmpty()) { "No connected test reports were produced. Check the device and test runner." }
        reports.forEach { report ->
            val ranTests = report.useLines { lines -> lines.any { it.trimStart().startsWith("<testcase ") } }
            check(ranTests) { "No tests ran in " + report.name + ". Check the APK installation and runner output." }
        }
    }
}
