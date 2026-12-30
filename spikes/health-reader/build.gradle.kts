plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.fernandocorreia.khepri.spike.health.reader"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.fernandocorreia.khepri.spike.health.reader"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "s4"
    }
}

kotlin { jvmToolchain(21) }

dependencies {
    constraints { implementation(libs.guava) }
    implementation(libs.health.connect.client)
    implementation(libs.activity)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.work.runtime)
}
