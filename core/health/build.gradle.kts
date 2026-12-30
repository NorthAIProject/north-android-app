plugins {
    id("khepri.core")
    id("khepri.hilt")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    constraints { implementation(libs.guava) }
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:api"))
    implementation(project(":core:network"))
    implementation(libs.health.connect.client)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.retrofit)

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.okhttp)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.robolectric.shadows)
    testRuntimeOnly(libs.junit.vintage.engine)
}
