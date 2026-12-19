package com.fernandocorreia.khepri.feature.settings.domain.model

/**
 * The account card (`/settings/profile`). The appearance is not part of it: only the appearance picker sends it, so a
 * page holding an older profile cannot undo a newer choice (iOS `SettingsService.save`).
 */
data class Profile(
    val email: String,
    val displayName: String,
    val timezone: String,
    val locale: String,
    val coachingStyle: String,
    val coachingTone: CoachingTone,
)

/** [Unknown] is a tone this build does not know: shown unselected, and the profile is not saved until one is picked. */
enum class CoachingTone {
    Direct,
    Warm,
    Analytical,
    ToughLove,
    Unknown,
}

/** `/settings/preferences`. [defaultGoal] and [defaultMacroSplit] are sent back as they came. */
data class Preferences(val units: UnitsSystem, val defaultGoal: String, val defaultMacroSplit: String)

enum class UnitsSystem {
    Metric,
    Imperial,
    Unknown,
}

/**
 * `/settings/notifications`, every field, so a save sends back what it did not change. [coachCheckIns] and
 * [coachAdjustsTraining] are null from a server that predates them: shown on, and sent only once set.
 */
data class NotificationSettings(
    val nudgeMissedCheckIn: Boolean,
    val nudgeGoalDeadline: Boolean,
    val coachActivity: Boolean,
    val trainingReminders: Boolean,
    val weeklyReportAuto: Boolean,
    val dailyBriefingAuto: Boolean,
    val statsDigestCadence: StatsDigestCadence,
    val quietHoursEnabled: Boolean,
    val quietStart: String,
    val quietEnd: String,
    val photoAskEnabled: Boolean,
    val photoEveryDays: Int,
    val photoReminderDays: Int,
    val briefingHour: Int,
    val eveningReflection: Boolean,
    val eveningHour: Int,
    val coachCheckIns: Boolean?,
    val coachAdjustsTraining: Boolean?,
)

enum class StatsDigestCadence {
    Off,
    Daily,
    Weekly,
    Monthly,
    Unknown,
}

/** One diet the coach and the meal planner can respect. */
data class Diet(val id: String, val name: String, val description: String, val selected: Boolean)
