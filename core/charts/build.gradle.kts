plugins {
    id("khepri.core")
    id("khepri.compose")
    id("khepri.screenshot")
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(libs.vico.compose)
    implementation(libs.compose.ui.tooling.preview)

    testImplementation(project(":core:screenshot"))
}
