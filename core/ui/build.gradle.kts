plugins {
    id("khepri.core")
    id("khepri.compose")
    id("khepri.screenshot")
}

dependencies {
    implementation(libs.compose.ui.tooling.preview)
    api(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(libs.lifecycle.runtime.compose)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.activity.compose)
    implementation(libs.browser)
    testImplementation(project(":core:testing"))
    testImplementation(libs.robolectric.shadows)
}
