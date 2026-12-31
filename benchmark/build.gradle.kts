plugins {
    alias(libs.plugins.androidTest)
}

android {
    namespace = "com.suna.measure"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    targetProjectPath = ":app"
    defaultConfig {
        minSdk = 29
        targetSdk = libs.versions.targetSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        val javaVersion = JavaVersion.toVersion(libs.versions.jvm.get())
        sourceCompatibility = javaVersion
        targetCompatibility = javaVersion
    }
    buildTypes {
        for (variant in listOf("profile", "benchmark")) {
            create(variant) {
                isDebuggable = true
                signingConfig = signingConfigs.getByName("debug")
                matchingFallbacks += "release"
            }
        }
    }
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

androidComponents {
    beforeVariants { it.enable = it.buildType in setOf("benchmark", "profile") }
}

dependencies {
    implementation(libs.test.junit)
    implementation(libs.test.runner)
    implementation(libs.test.macrobenchmark)
    implementation(libs.test.uiautomator)
}
