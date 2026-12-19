package com.fernandocorreia.khepri.feature.settings.data.remote

import com.fernandocorreia.khepri.core.api.model.DietSettingsDto
import com.fernandocorreia.khepri.core.api.model.NotificationSettingsDto
import com.fernandocorreia.khepri.core.api.model.PreferencesDto
import com.fernandocorreia.khepri.core.api.model.ProfileDto
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.model.Diet
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem

internal fun ProfileDto.toProfile(): Profile =
    Profile(
        email = email,
        displayName = displayName,
        timezone = timezone,
        locale = locale,
        coachingStyle = coachingStyle,
        coachingTone =
            when (coachingTone) {
                ProfileDto.CoachingTone.DIRECT -> CoachingTone.Direct
                ProfileDto.CoachingTone.WARM -> CoachingTone.Warm
                ProfileDto.CoachingTone.ANALYTICAL -> CoachingTone.Analytical
                ProfileDto.CoachingTone.TOUGH_LOVE -> CoachingTone.ToughLove
                ProfileDto.CoachingTone.UNKNOWN -> CoachingTone.Unknown
            },
    )

/**
 * The request for a profile save, without the appearance (left out keeps the stored one). An unknown tone cannot be
 * sent back as it came, so the screen never saves one: this throws rather than send the placeholder.
 */
internal fun Profile.toRequest(): ProfileDto =
    ProfileDto(
        email = email,
        displayName = displayName,
        timezone = timezone,
        locale = locale,
        coachingStyle = coachingStyle,
        coachingTone =
            when (coachingTone) {
                CoachingTone.Direct -> ProfileDto.CoachingTone.DIRECT
                CoachingTone.Warm -> ProfileDto.CoachingTone.WARM
                CoachingTone.Analytical -> ProfileDto.CoachingTone.ANALYTICAL
                CoachingTone.ToughLove -> ProfileDto.CoachingTone.TOUGH_LOVE
                CoachingTone.Unknown -> error("an unknown coaching tone is never saved")
            },
        appearance = null,
    )

internal fun PreferencesDto.toPreferences(): Preferences =
    Preferences(
        units =
            when (unitsSystem) {
                PreferencesDto.UnitsSystem.METRIC -> UnitsSystem.Metric
                PreferencesDto.UnitsSystem.IMPERIAL -> UnitsSystem.Imperial
                PreferencesDto.UnitsSystem.UNKNOWN -> UnitsSystem.Unknown
            },
        defaultGoal = defaultGoal,
        defaultMacroSplit = defaultMacroSplit,
    )

internal fun Preferences.toRequest(): PreferencesDto =
    PreferencesDto(
        unitsSystem =
            when (units) {
                UnitsSystem.Metric -> PreferencesDto.UnitsSystem.METRIC
                UnitsSystem.Imperial -> PreferencesDto.UnitsSystem.IMPERIAL
                UnitsSystem.Unknown -> error("unknown units are never saved")
            },
        defaultGoal = defaultGoal,
        defaultMacroSplit = defaultMacroSplit,
    )

internal fun NotificationSettingsDto.toSettings(): NotificationSettings =
    NotificationSettings(
        nudgeMissedCheckIn = nudgeMissedCheckIn,
        nudgeGoalDeadline = nudgeGoalDeadline,
        coachActivity = coachActivity,
        trainingReminders = trainingReminders,
        weeklyReportAuto = weeklyReportAuto,
        dailyBriefingAuto = dailyBriefingAuto,
        statsDigestCadence =
            when (statsDigestCadence) {
                NotificationSettingsDto.StatsDigestCadence.OFF -> StatsDigestCadence.Off
                NotificationSettingsDto.StatsDigestCadence.DAILY -> StatsDigestCadence.Daily
                NotificationSettingsDto.StatsDigestCadence.WEEKLY -> StatsDigestCadence.Weekly
                NotificationSettingsDto.StatsDigestCadence.MONTHLY -> StatsDigestCadence.Monthly
                NotificationSettingsDto.StatsDigestCadence.UNKNOWN -> StatsDigestCadence.Unknown
            },
        quietHoursEnabled = quietHoursEnabled,
        quietStart = quietStart,
        quietEnd = quietEnd,
        photoAskEnabled = photoAskEnabled,
        photoEveryDays = photoEveryDays,
        photoReminderDays = photoReminderDays,
        briefingHour = briefingHour,
        eveningReflection = eveningReflection,
        eveningHour = eveningHour,
        coachCheckIns = coachCheckIns,
        coachAdjustsTraining = coachAdjustsTraining,
    )

internal fun NotificationSettings.toRequest(): NotificationSettingsDto =
    NotificationSettingsDto(
        nudgeMissedCheckIn = nudgeMissedCheckIn,
        nudgeGoalDeadline = nudgeGoalDeadline,
        coachActivity = coachActivity,
        trainingReminders = trainingReminders,
        weeklyReportAuto = weeklyReportAuto,
        dailyBriefingAuto = dailyBriefingAuto,
        statsDigestCadence =
            when (statsDigestCadence) {
                StatsDigestCadence.Off -> NotificationSettingsDto.StatsDigestCadence.OFF
                StatsDigestCadence.Daily -> NotificationSettingsDto.StatsDigestCadence.DAILY
                StatsDigestCadence.Weekly -> NotificationSettingsDto.StatsDigestCadence.WEEKLY
                StatsDigestCadence.Monthly -> NotificationSettingsDto.StatsDigestCadence.MONTHLY
                StatsDigestCadence.Unknown -> error("an unknown digest cadence is never saved")
            },
        quietHoursEnabled = quietHoursEnabled,
        quietStart = quietStart,
        quietEnd = quietEnd,
        photoAskEnabled = photoAskEnabled,
        photoEveryDays = photoEveryDays,
        photoReminderDays = photoReminderDays,
        briefingHour = briefingHour,
        eveningReflection = eveningReflection,
        eveningHour = eveningHour,
        coachCheckIns = coachCheckIns,
        coachAdjustsTraining = coachAdjustsTraining,
    )

internal fun DietSettingsDto.toDiets(): List<Diet> = diets.map {
    Diet(id = it.id, name = it.name, description = it.description, selected = it.selected)
}
