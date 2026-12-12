plugins {
    id("khepri.core")
    id("khepri.hilt")
}

android {
    // The contract's golden responses are the test fixtures.
    sourceSets.getByName("test").resources.srcDir(rootProject.file("core/api/contract/golden"))
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:api"))
    implementation(project(":core:network"))
    implementation(project(":core:datastore"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.retrofit)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockwebserver)
}
