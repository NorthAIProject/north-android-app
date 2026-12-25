plugins { id("khepri.feature.domain") }

dependencies {
    implementation(libs.javax.inject)
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
}
