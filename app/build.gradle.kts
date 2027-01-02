plugins {
    id("khepri.android.application")
    id("khepri.compose")
    id("khepri.hilt")
    id("khepri.screenshot")
}

// The local backend's port on the dev machine; KHEPRI_API_PORT moves it when another program holds 8090.
val localApiPort = providers.environmentVariable("KHEPRI_API_PORT").map(String::toInt).getOrElse(8090)

android {
    namespace = "com.fernandocorreia.khepri"
    defaultConfig {
        applicationId = "com.fernandocorreia.khepri"
        versionCode = 1
        versionName = "0.1.0"
    }
    // Without it a library's French decides for a phone set to French, then Spanish, and the app shows English.
    androidResources { localeFilters += listOf("en", "es", "pt-rPT", "pt-rBR") }
    // Play would leave out the languages the phone does not speak, and Settings offers all four.
    bundle { language { enableSplit = false } }
    buildFeatures { buildConfig = true }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:$localApiPort\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "API_BASE_URL", "\"https://kheprios.com\"")
        }
        // Release code (R8, resource shrinking) against the local backend, signed with the debug key: for the smoke
        // flow and R8 checks. Never uploaded. It copies `release`, so it must come after it.
        create("minified") {
            initWith(getByName("release"))
            applicationIdSuffix = ".minified"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:$localApiPort\"")
        }
    }
    // What only the two local builds have: made-up movement for the flows. Release never compiles it.
    sourceSets {
        getByName("debug").kotlin.directories.add("src/local/kotlin")
        getByName("minified").kotlin.directories.add("src/local/kotlin")
    }
}

/**
 * Release reaches only kheprios.com over TLS: what lets local builds reach a dev machine must never merge into it.
 * Checks the merged manifest, the network security configs in the release source sets, and the base URL.
 */
abstract class VerifyReleaseManifest : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val manifest: RegularFileProperty

    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val networkConfigs: ConfigurableFileCollection

    @get:Input abstract val apiBaseUrl: Property<String>

    @TaskAction
    fun verify() {
        val text = manifest.get().asFile.readText()
        check("android.permission.ACCESS_LOCAL_NETWORK" !in text) { "release must not ask for ACCESS_LOCAL_NETWORK" }
        check("DemoHealth" !in text) { "release must not have made-up movement" }
        check("PlaceWidget" !in text) { "release must not have the flows' way to place a widget" }
        check("usesCleartextTraffic=\"true\"" !in text) { "release must not allow cleartext" }
        // What a provider hands out is reached through one grant at a time, never by asking.
        Regex("<provider[^>]*>")
            .findAll(text)
            .map { it.value }
            .filter { "grantUriPermissions=\"true\"" in it }
            .forEach {
                check("android:exported=\"false\"" in it) { "release must not export a provider of files: $it" }
            }
        networkConfigs.files.forEach { config ->
            check("cleartextTrafficPermitted=\"true\"" !in config.readText()) {
                "release must not allow cleartext: $config"
            }
        }
        check(apiBaseUrl.get().startsWith("\"https://")) { "release API_BASE_URL must be https: ${apiBaseUrl.get()}" }
    }
}

androidComponents {
    // A build type that copies `release` before `release` is configured gets no R8 and still builds. Fail instead.
    onVariants(selector().withBuildType("release")) { variant ->
        check(variant.isMinifyEnabled) { "release must run R8" }
        val verify =
            tasks.register<VerifyReleaseManifest>("verifyReleaseManifest") {
                manifest.set(variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.MERGED_MANIFEST))
                networkConfigs.from(
                    listOf("main", "release")
                        .map { layout.projectDirectory.file("src/$it/res/xml/network_security_config.xml") }
                        .filter { it.asFile.exists() }
                )
                apiBaseUrl.set(
                    checkNotNull(variant.buildConfigFields).map { it.getValue("API_BASE_URL").value.toString() }
                )
            }
        tasks.named("check") { dependsOn(verify) }
    }
    onVariants(selector().withBuildType("minified")) { check(it.isMinifyEnabled) { "minified must run R8" } }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:api"))
    implementation(project(":core:network"))
    implementation(project(":core:datastore"))
    implementation(project(":core:database"))
    implementation(project(":core:health"))
    implementation(project(":core:notifications"))
    implementation(project(":core:navigation"))
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime)
    implementation(libs.androidx.hilt.work)
    implementation(project(":core:session"))
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:auth:domain"))
    implementation(project(":feature:auth:ui"))
    implementation(project(":feature:auth:data"))
    implementation(project(":feature:today:data"))
    implementation(project(":feature:today:ui"))
    implementation(project(":feature:checkins:data"))
    implementation(project(":feature:checkins:ui"))
    implementation(project(":feature:onboarding:data"))
    implementation(project(":feature:onboarding:ui"))
    implementation(project(":feature:coach:data"))
    implementation(project(":feature:coach:ui"))
    implementation(project(":feature:settings:domain"))
    implementation(project(":feature:settings:data"))
    implementation(project(":feature:settings:ui"))
    implementation(project(":feature:progress:data"))
    implementation(project(":feature:progress:ui"))
    implementation(project(":feature:reviews:data"))
    implementation(project(":feature:reviews:ui"))
    implementation(project(":feature:friends:domain"))
    implementation(project(":feature:friends:data"))
    implementation(project(":feature:friends:ui"))
    implementation(project(":feature:crews:data"))
    implementation(project(":feature:crews:ui"))
    implementation(project(":feature:widgets:domain"))
    implementation(project(":feature:widgets:data"))
    implementation(project(":feature:widgets:ui"))
    implementation(project(":feature:share:ui"))
    implementation(project(":feature:training:data"))
    implementation(project(":feature:training:ui"))
    implementation(project(":feature:workout:data"))
    implementation(project(":feature:workout:ui"))
    implementation(project(":feature:planimport:data"))
    implementation(project(":feature:planimport:ui"))
    implementation(project(":feature:nutrition:data"))
    implementation(project(":feature:nutrition:ui"))
    implementation(project(":feature:wellbeing:data"))
    implementation(project(":feature:wellbeing:ui"))
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.compose.ui.tooling.preview)
    testImplementation(project(":core:screenshot"))
    testImplementation(project(":feature:share:domain"))
    testImplementation(libs.hilt.android.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.robolectric.shadows)
    testImplementation(libs.okhttp)
}
