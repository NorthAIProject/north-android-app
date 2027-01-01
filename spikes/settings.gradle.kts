pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "khepri-spikes"

include(":client")
include(":nav3")
include(":health-seeder")
include(":health-reader")
include(":alarms")
