plugins { id("khepri.feature.ui") }

dependencies {
    implementation(project(":core:common"))
    implementation(libs.glance.appwidget)
    implementation(libs.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(project(":core:screenshot"))
    testImplementation(libs.robolectric)
    testImplementation(libs.work.testing)
}
