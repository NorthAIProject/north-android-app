plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.fernandocorreia.khepri.spike.alarms"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.fernandocorreia.khepri.spike.alarms"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "s6"
    }
}

kotlin { jvmToolchain(21) }
