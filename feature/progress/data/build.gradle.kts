plugins { id("khepri.feature.data") }

android {
    // The contract's golden responses are the test fixtures.
    sourceSets.getByName("test").resources.srcDir(rootProject.file("core/api/contract/golden"))
}

dependencies {
    testImplementation(libs.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlinx.serialization.json)
}
