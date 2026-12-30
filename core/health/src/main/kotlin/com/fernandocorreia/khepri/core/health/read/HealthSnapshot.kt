package com.fernandocorreia.khepri.core.health.read

import com.fernandocorreia.khepri.core.model.DailyAmount

/** What a day has one figure for, under the server's name and in its unit. */
internal enum class DailyMetric(val wire: String, val unit: String) {
    Steps("steps", "count"),
    ActiveCalories("active_calories", "kcal"),
    RestingHeartRate("resting_heart_rate", "count/min"),

    /** Not Apple's `hrv_sdnn`: another measure in the same unit, so one name for both would mix two scales. */
    HeartRateVariability("hrv_rmssd", "ms"),
    Vo2Max("vo2max", "ml/kg/min"),
    Asleep("sleep_asleep", "min"),
    Water("dietary_water", "ml"),
    FoodEnergy("dietary_energy", "kcal"),
    Protein("dietary_protein", "g"),
    Carbohydrate("dietary_carbs", "g"),
    Fat("dietary_fat", "g"),
    VitaminA("dietary_vitamin_a", "mcg"),
    VitaminC("dietary_vitamin_c", "mg"),
    VitaminD("dietary_vitamin_d", "mcg"),
    Distance("distance_walking_running", "km"),
    Floors("flights_climbed", "count"),
    Mindful("mindful_minutes", "min"),
    RespiratoryRate("respiratory_rate", "count/min"),
    OxygenSaturation("spo2", "%"),
}

/** A workout with what was measured during it, by the app that recorded it. */
internal data class MeasuredExercise(val record: ExerciseRecord, val figures: Map<HealthTotal, Double> = emptyMap())

/** Everything one sync read. Lives in memory only, and only until it is sent. */
internal data class HealthSnapshot(
    val daily: Map<DailyMetric, List<DailyAmount>> = emptyMap(),
    /** The day's last weighing, in kilograms. */
    val weight: List<DailyAmount> = emptyList(),
    val stages: List<StageBlock> = emptyList(),
    val pressures: List<PressureReading> = emptyList(),
    val exercises: List<MeasuredExercise> = emptyList(),
)
