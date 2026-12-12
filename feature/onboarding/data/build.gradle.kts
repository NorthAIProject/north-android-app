plugins {
    id("khepri.feature.data")
    alias(libs.plugins.kotlin.serialization)
}

android {
    // The contract's golden responses are the test fixtures.
    sourceSets.getByName("test").resources.srcDir(rootProject.file("core/api/contract/golden"))
}

dependencies {
    implementation(project(":core:common"))
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
