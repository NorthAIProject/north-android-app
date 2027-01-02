pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "khepri"

include(":app")

include(
    ":core:model",
    ":core:common",
    ":core:api",
    ":core:network",
    ":core:datastore",
    ":core:database",
    ":core:session",
    ":core:health",
    ":core:notifications",
)

include(":core:designsystem", ":core:ui", ":core:testing", ":core:screenshot", ":core:navigation", ":core:charts")

include(":feature:auth:domain", ":feature:auth:data", ":feature:auth:ui")

include(":feature:today:domain", ":feature:today:data", ":feature:today:ui")

include(":feature:checkins:domain", ":feature:checkins:data", ":feature:checkins:ui")

include(":feature:onboarding:domain", ":feature:onboarding:data", ":feature:onboarding:ui")

include(":feature:coach:domain", ":feature:coach:data", ":feature:coach:ui")

include(":feature:settings:domain", ":feature:settings:data", ":feature:settings:ui")

include(":feature:progress:domain", ":feature:progress:data", ":feature:progress:ui")

include(":feature:training:domain", ":feature:training:data", ":feature:training:ui")

include(":feature:workout:domain", ":feature:workout:data", ":feature:workout:ui")

include(":feature:planimport:domain", ":feature:planimport:data", ":feature:planimport:ui")

include(":feature:nutrition:domain", ":feature:nutrition:data", ":feature:nutrition:ui")

include(":feature:wellbeing:domain", ":feature:wellbeing:data", ":feature:wellbeing:ui")

include(":feature:reviews:domain", ":feature:reviews:data", ":feature:reviews:ui")

include(":feature:friends:domain", ":feature:friends:data", ":feature:friends:ui")

include(":feature:crews:domain", ":feature:crews:data", ":feature:crews:ui")

include(":feature:widgets:domain", ":feature:widgets:data", ":feature:widgets:ui")

include(":feature:share:domain", ":feature:share:ui")

include(":detekt-rules")

project(":detekt-rules").projectDir = file("build-logic/detekt-rules")
