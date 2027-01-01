plugins {
    id("khepri.core")
    id("khepri.hilt")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core:common"))
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric.shadows)
    testRuntimeOnly(libs.robolectric)
    testRuntimeOnly(libs.junit.vintage.engine)
}
