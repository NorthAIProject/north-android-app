package com.fernandocorreia.khepri.core.health

/** A kind of data the person allows on its own, and the permission for it. */
internal enum class HealthKind(val permission: String) {
    Steps("android.permission.health.READ_STEPS"),
    Distance("android.permission.health.READ_DISTANCE"),
    Floors("android.permission.health.READ_FLOORS_CLIMBED"),
    Elevation("android.permission.health.READ_ELEVATION_GAINED"),
    ActiveCalories("android.permission.health.READ_ACTIVE_CALORIES_BURNED"),
    Exercise("android.permission.health.READ_EXERCISE"),
    Vo2Max("android.permission.health.READ_VO2_MAX"),
    HeartRate("android.permission.health.READ_HEART_RATE"),
    RestingHeartRate("android.permission.health.READ_RESTING_HEART_RATE"),
    HeartRateVariability("android.permission.health.READ_HEART_RATE_VARIABILITY"),
    RespiratoryRate("android.permission.health.READ_RESPIRATORY_RATE"),
    OxygenSaturation("android.permission.health.READ_OXYGEN_SATURATION"),
    BloodPressure("android.permission.health.READ_BLOOD_PRESSURE"),
    Sleep("android.permission.health.READ_SLEEP"),
    Mindfulness("android.permission.health.READ_MINDFULNESS"),
    Hydration("android.permission.health.READ_HYDRATION"),
    Nutrition("android.permission.health.READ_NUTRITION"),
    Weight("android.permission.health.READ_WEIGHT"),
}

internal fun Set<HealthKind>.permissions(): Set<String> = map { it.permission }.toSet()

/**
 * What else the app asks Health Connect for. Not a [HealthKind]: neither lets it read anything by itself, so neither
 * switches the sync on, nor brings the first days back when it is allowed later.
 */
internal enum class HealthUse(val permission: String) {
    SaveWorkouts("android.permission.health.WRITE_EXERCISE"),
    ReadInBackground("android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"),
}
