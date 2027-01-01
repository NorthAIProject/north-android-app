package com.fernandocorreia.khepri.feature.settings.ui.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.TimeDialog
import com.fernandocorreia.khepri.core.ui.TimeRow
import com.fernandocorreia.khepri.core.ui.rememberExactAlarmSettings
import com.fernandocorreia.khepri.core.ui.rememberNotificationAllow
import com.fernandocorreia.khepri.core.ui.rememberNotificationAsk
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage

@Composable
internal fun NotificationsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val askNotifications = rememberNotificationAsk { viewModel.onEvent(NotificationsEvent.InFront) }
    val allowNotifications = rememberNotificationAllow()
    val allowExact = rememberExactAlarmSettings()
    CollectEffects(viewModel.effects) {
        when (it) {
            NotificationsEffect.AskNotifications -> askNotifications()
            NotificationsEffect.AllowNotifications -> allowNotifications()
            NotificationsEffect.OpenExactAlarms -> allowExact()
        }
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(NotificationsEvent.InFront)
        onPauseOrDispose {}
    }
    NotificationsContent(state, viewModel::onEvent, onBack, modifier)
}

/**
 * iOS `NotificationSettings`: nudges, the coach's own messages, what is written for the person and when, the evening
 * reflection, quiet hours and progress photos, saved from the top bar; and this phone's own workout reminders.
 */
@Composable
internal fun NotificationsContent(
    state: NotificationsUiState,
    onEvent: (NotificationsEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.notifications),
        editable = state.settings,
        onBack = onBack,
        onRetry = { onEvent(NotificationsEvent.Retry) },
        tag = "notifications-page",
        modifier = modifier,
        onSave = { onEvent(NotificationsEvent.Save) },
        canSave = state.canSave,
    ) { settings ->
        val toggle = { switch: NotificationSwitch, on: Boolean -> onEvent(NotificationsEvent.Toggle(switch, on)) }
        GroupedSection(header = stringResource(R.string.nudges)) {
            Toggle(NotificationSwitch.MissedCheckIn, R.string.missed_check_in, settings, toggle)
            Toggle(NotificationSwitch.GoalDeadlines, R.string.goal_deadlines, settings, toggle)
            Toggle(NotificationSwitch.TrainingReminders, R.string.training_reminders, settings, toggle)
            Toggle(NotificationSwitch.CoachActivity, R.string.coach_activity, settings, toggle)
        }
        GroupedSection(
            header = stringResource(R.string.your_coach_2),
            footer = stringResource(R.string.at_most_once_a_day_when_it_notices),
        ) {
            Toggle(NotificationSwitch.CoachCheckIns, R.string.let_my_coach_message_me_first, settings, toggle)
            Toggle(
                NotificationSwitch.CoachAdjustsTraining,
                R.string.let_my_coach_lighten_a_session_when,
                settings,
                toggle,
                enabled = NotificationSwitch.CoachCheckIns.isOn(settings),
            )
        }
        WrittenForYou(state, settings, onEvent, toggle)
        GroupedSection(footer = stringResource(R.string.once_an_evening_a_check_in_if_you_havent)) {
            Toggle(NotificationSwitch.EveningReflection, R.string.evening_reflection, settings, toggle)
            if (settings.eveningReflection) {
                HourRow(
                    label = stringResource(R.string.at),
                    hour = settings.eveningHour,
                    open = state.picker == NotificationPicker.EveningHour,
                    onOpen = { onEvent(NotificationsEvent.Open(NotificationPicker.EveningHour)) },
                    onDismiss = { onEvent(NotificationsEvent.Close) },
                    onPick = { onEvent(NotificationsEvent.PickHour(NotificationPicker.EveningHour, it)) },
                    tag = "notifications-evening-hour",
                )
            }
        }
        QuietHours(state, settings, onEvent, toggle)
        OnThisPhone(state, onEvent)
        GroupedSection {
            Toggle(NotificationSwitch.PhotoAsk, R.string.ask_for_progress_photos, settings, toggle)
            if (settings.photoAskEnabled) {
                StepperRow(
                    label = stringResource(R.string.every_x_days, settings.photoEveryDays),
                    value = settings.photoEveryDays,
                    range = NotificationsViewModel.EVERY_DAYS,
                    onChange = { onEvent(NotificationsEvent.PhotoEvery(it)) },
                    tag = "notifications-photo-every",
                )
                StepperRow(
                    label = stringResource(R.string.remind_after_x_days, settings.photoReminderDays),
                    value = settings.photoReminderDays,
                    range = NotificationsViewModel.REMIND_DAYS,
                    onChange = { onEvent(NotificationsEvent.PhotoRemindAfter(it)) },
                    tag = "notifications-photo-remind",
                )
            }
        }
    }
}

@Composable
private fun WrittenForYou(
    state: NotificationsUiState,
    settings: NotificationSettings,
    onEvent: (NotificationsEvent) -> Unit,
    toggle: (NotificationSwitch, Boolean) -> Unit,
) {
    val footer =
        if (state.needsCadence) stringResource(R.string.choose_a_stats_digest_to_save)
        else stringResource(R.string.the_briefing_reads_your_sleep_heart_rate)
    GroupedSection(header = stringResource(R.string.written_for_you), footer = footer) {
        Toggle(NotificationSwitch.DailyBriefing, R.string.daily_briefing, settings, toggle)
        if (settings.dailyBriefingAuto) {
            HourRow(
                label = stringResource(R.string.arrives_at),
                hour = settings.briefingHour,
                open = state.picker == NotificationPicker.BriefingHour,
                onOpen = { onEvent(NotificationsEvent.Open(NotificationPicker.BriefingHour)) },
                onDismiss = { onEvent(NotificationsEvent.Close) },
                onPick = { onEvent(NotificationsEvent.PickHour(NotificationPicker.BriefingHour, it)) },
                tag = "notifications-briefing-hour",
            )
        }
        Toggle(NotificationSwitch.WeeklyReport, R.string.weekly_report, settings, toggle)
        val cadences = CADENCES.map { (cadence, label) -> cadence to stringResource(label) }
        MenuRow(
            label = stringResource(R.string.stats_digest),
            value =
                cadences.firstOrNull { it.first == settings.statsDigestCadence }?.second
                    ?: stringResource(R.string.not_chosen),
            options = cadences,
            chosen = settings.statsDigestCadence,
            open = state.picker == NotificationPicker.StatsDigest,
            onOpen = { onEvent(NotificationsEvent.Open(NotificationPicker.StatsDigest)) },
            onDismiss = { onEvent(NotificationsEvent.Close) },
            onPick = { onEvent(NotificationsEvent.PickCadence(it)) },
            tag = "notifications-stats-digest",
        )
    }
}

@Composable
private fun QuietHours(
    state: NotificationsUiState,
    settings: NotificationSettings,
    onEvent: (NotificationsEvent) -> Unit,
    toggle: (NotificationSwitch, Boolean) -> Unit,
) {
    GroupedSection(footer = stringResource(R.string.nothing_is_sent_during_quiet_hours_in)) {
        Toggle(NotificationSwitch.QuietHours, R.string.quiet_hours, settings, toggle)
        if (settings.quietHoursEnabled) {
            TimeRow(
                label = stringResource(R.string.from),
                time = state.quietStart,
                onOpen = { onEvent(NotificationsEvent.Open(NotificationPicker.QuietStart)) },
                tag = "notifications-quiet-start",
            )
            TimeRow(
                label = stringResource(R.string.until),
                time = state.quietEnd,
                onOpen = { onEvent(NotificationsEvent.Open(NotificationPicker.QuietEnd)) },
                tag = "notifications-quiet-end",
            )
        }
    }
    val which = state.picker?.takeIf { it == NotificationPicker.QuietStart || it == NotificationPicker.QuietEnd }
    if (which != null && settings.quietHoursEnabled) {
        val start = which == NotificationPicker.QuietStart
        TimeDialog(
            title = stringResource(if (start) R.string.from else R.string.until),
            time = if (start) state.quietStart else state.quietEnd,
            onDismiss = { onEvent(NotificationsEvent.Close) },
            onPick = { onEvent(NotificationsEvent.PickTime(which, it)) },
        )
    }
}

/** iOS `WorkoutReminderSection`, and what Android must allow for it. */
@Composable
private fun OnThisPhone(state: NotificationsUiState, onEvent: (NotificationsEvent) -> Unit) {
    GroupedSection(
        header = stringResource(R.string.on_this_phone),
        footer = stringResource(R.string.from_the_start_times_on_this_phone),
    ) {
        SwitchRow(
            label = stringResource(R.string.before_each_workout),
            checked = state.reminders.enabled,
            onCheckedChange = { onEvent(NotificationsEvent.Remind(on = it)) },
            modifier = Modifier.testTag("notifications-before-workout"),
        )
        if (state.reminders.enabled) {
            val leads = NotificationsViewModel.LEADS.map { it to leadText(it) }
            MenuRow(
                label = stringResource(R.string.remind_me),
                value = leadText(state.reminders.leadMinutes),
                options = leads,
                chosen = state.reminders.leadMinutes,
                open = state.picker == NotificationPicker.ReminderLead,
                onOpen = { onEvent(NotificationsEvent.Open(NotificationPicker.ReminderLead)) },
                onDismiss = { onEvent(NotificationsEvent.Close) },
                onPick = { onEvent(NotificationsEvent.Remind(leadMinutes = it)) },
                tag = "notifications-reminder-lead",
            )
            if (!state.permissions.notifications) {
                NavigationRow(
                    label = stringResource(R.string.allow_notifications),
                    onClick = { onEvent(NotificationsEvent.AllowNotifications) },
                    modifier = Modifier.testTag("notifications-allow"),
                    detail = stringResource(R.string.notifications_are_off_on_this_phone),
                )
            } else if (!state.permissions.exact) {
                NavigationRow(
                    label = stringResource(R.string.remind_at_the_exact_minute),
                    onClick = { onEvent(NotificationsEvent.AllowExact) },
                    modifier = Modifier.testTag("notifications-allow-exact"),
                    detail = stringResource(R.string.without_exact_alarms_a_reminder_can_come_early),
                )
            }
        }
    }
}

@Composable
private fun leadText(minutes: Int): String =
    if (minutes == 0) stringResource(R.string.at_the_start_time) else stringResource(R.string.x_minutes_before, minutes)

@Composable
private fun Toggle(
    switch: NotificationSwitch,
    label: Int,
    settings: NotificationSettings,
    onToggle: (NotificationSwitch, Boolean) -> Unit,
    enabled: Boolean = true,
) {
    SwitchRow(
        label = stringResource(label),
        checked = switch.isOn(settings),
        onCheckedChange = { onToggle(switch, it) },
        enabled = enabled,
        modifier = Modifier.testTag("notifications-${switch.tag}"),
    )
}

private val TAGS =
    NotificationSwitch.entries.associateWith { it.name.replace(Regex("(?<=[a-z])(?=[A-Z])"), "-").lowercase() }

private val NotificationSwitch.tag: String
    get() = TAGS.getValue(this)

private val CADENCES =
    listOf(
        StatsDigestCadence.Off to R.string.off,
        StatsDigestCadence.Daily to R.string.daily,
        StatsDigestCadence.Weekly to R.string.weekly,
        StatsDigestCadence.Monthly to R.string.monthly,
    )

internal val previewNotifications =
    NotificationSettings(
        nudgeMissedCheckIn = true,
        nudgeGoalDeadline = true,
        coachActivity = false,
        trainingReminders = true,
        weeklyReportAuto = true,
        dailyBriefingAuto = true,
        statsDigestCadence = StatsDigestCadence.Weekly,
        quietHoursEnabled = true,
        quietStart = "22:00",
        quietEnd = "07:05",
        photoAskEnabled = true,
        photoEveryDays = 14,
        photoReminderDays = 2,
        briefingHour = 7,
        eveningReflection = true,
        eveningHour = 21,
        coachCheckIns = null,
        coachAdjustsTraining = false,
    )

@Preview
@Composable
private fun NotificationsContentPreview() {
    KhepriTheme {
        NotificationsContent(
            NotificationsUiState(Editable(previewNotifications, previewNotifications)),
            onEvent = {},
            onBack = {},
        )
    }
}
