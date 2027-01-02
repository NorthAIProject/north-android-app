plugins { id("khepri.feature.domain") }

// The server's own examples, which the form's live line is held to.
sourceSets.test { resources.srcDir(rootProject.file("core/api/contract/vectors")) }

dependencies {
    implementation(libs.javax.inject)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlinx.serialization.json)
}
