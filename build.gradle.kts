buildscript {
    dependencies { classpath(libs.kotlin.gradle) }
}

plugins {
    alias(libs.plugins.android) apply false
    alias(libs.plugins.androidTest) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.ksp) apply false
}
