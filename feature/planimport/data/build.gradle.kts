plugins { id("khepri.feature.data") }

android {
    // The contract's golden responses are test fixtures too.
    sourceSets.getByName("test").resources.srcDir(rootProject.file("core/api/contract/golden"))
}

dependencies {
    implementation(project(":core:common"))
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
