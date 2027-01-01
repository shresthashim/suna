import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    jacoco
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

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.95".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                minimum = "0.85".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestReport, tasks.jacocoTestCoverageVerification)
}
