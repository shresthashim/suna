plugins {
    alias(libs.plugins.androidTest)
}

android {
    namespace = "com.suna.measure"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    targetProjectPath = ":app"
    defaultConfig {
        minSdk = 29
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
