plugins {
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room3) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.openapi.generator) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.dependency.analysis)
    id("khepri.module-graph")
}

spotless {
    val ktfmt = libs.versions.ktfmt.get()
    kotlin {
        target("build-logic/convention/src/**/*.kt")
        ktfmt(ktfmt).kotlinlangStyle().configure { it.setMaxWidth(120) }
    }
    kotlinGradle {
        target("*.gradle.kts", "build-logic/*.gradle.kts", "build-logic/convention/*.gradle.kts")
        ktfmt(ktfmt).kotlinlangStyle().configure { it.setMaxWidth(120) }
    }
}

dependencyAnalysis {
    issues {
        all {
            onAny { severity("fail") }
            onUsedTransitiveDependencies { severity("ignore") }
            onIncorrectConfiguration { severity("ignore") }
            onUnusedDependencies { exclude("com.google.dagger:hilt-android") }
        }
        // Test support with no UI of its own: khepri.compose adds material3 to every Compose module.
        project(":core:screenshot") { onUnusedDependencies { exclude("androidx.compose.material3:material3") } }
        // Reads only, so nothing from :core:common yet: khepri.feature.domain adds it to every domain module.
        project(":feature:progress:domain") { onUnusedDependencies { exclude(":core:common") } }
        // Asks the other features, never the server: khepri.feature.data adds the API to every data module.
        project(":feature:widgets:data") {
            onUnusedDependencies { exclude(":core:api", "com.squareup.retrofit2:retrofit") }
            onRuntimeOnly { exclude(":core:network") }
        }
        // Drawn by Glance, not by Compose UI: khepri.feature.ui adds both.
        project(":feature:widgets:ui") {
            onUnusedDependencies {
                exclude("androidx.compose.material3:material3", "androidx.compose.ui:ui-test-junit4")
            }
        }
    }
    structure {
        bundle("junit-jupiter") { includeGroup("org.junit.jupiter") }
        // The library holds only the face model; its classes come with what it depends on.
        bundle("mlkit-face-detection") {
            includeGroup("com.google.mlkit")
            includeDependency("com.google.android.gms:play-services-mlkit-face-detection")
        }
        bundle("roborazzi") { includeGroup("io.github.takahirom.roborazzi") }
    }
}

val checkTranslations =
    tasks.register<Exec>("checkTranslations") {
        description = "Fails when a string is missing from, or extra in, any locale of any module."
        group = "verification"
        commandLine("python3", "tools/check_translations.py")
    }

val testStringTools =
    tasks.register<Exec>("testStringTools") {
        description = "Runs the tests of the tools in tools/."
        group = "verification"
        commandLine("python3", "-m", "unittest", "discover", "-s", "tools", "-p", "test_*.py")
    }

tasks.named("check") {
    dependsOn("assertModuleGraph", "buildHealth", "spotlessCheck", checkTranslations, testStringTools)
}
