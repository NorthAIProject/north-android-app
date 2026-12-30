plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.fernandocorreia.khepri.spike.health.seeder"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.fernandocorreia.khepri.spike.health.seeder"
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
}
