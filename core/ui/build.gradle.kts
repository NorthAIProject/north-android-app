plugins {
    id("khepri.core")
    id("khepri.compose")
    id("khepri.screenshot")
}

dependencies {
    implementation(libs.compose.ui.tooling.preview)
    api(project(":core:model"))
    api(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(libs.lifecycle.runtime.compose)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.activity.compose)
    implementation(libs.browser)
    implementation(libs.health.connect.client)
    constraints { implementation(libs.guava) }
    testImplementation(project(":core:screenshot"))
    testImplementation(project(":core:testing"))
    testImplementation(libs.robolectric.shadows)
}
