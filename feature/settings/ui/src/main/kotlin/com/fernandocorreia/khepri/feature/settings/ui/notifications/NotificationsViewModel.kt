package com.fernandocorreia.khepri.feature.settings.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.ReminderAccess
import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderPermissions
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.domain.usecase.ChooseReminders
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadNotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveNotificationSettings
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditableCard
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings → Notifications (iOS `NotificationSettings`): what the server sends and when, saved from the top bar. A
 * digest cadence this build does not know shows unpicked and keeps Save off until one is. A reload keeps unsaved edits.
 * Which picker is open is not kept across process death: the edits it belongs to are not either. The workout reminders
 * are this phone's own, and changed at once.
 */
@HiltViewModel
class NotificationsViewModel
@Inject
constructor(
    load: LoadNotificationSettings,
    private val saveSettings: SaveNotificationSettings,
    reminders: WorkoutReminders,
    private val chooseReminders: ChooseReminders,
    private val access: ReminderAccess,
) : ViewModel() {
    private val card = EditableCard(viewModelScope, { load() })
    private val picker = MutableStateFlow<NotificationPicker?>(null)
    private val permissions = MutableStateFlow(access.read())
    private val asks = Channel<NotificationsEffect>(Channel.BUFFERED)
    val effects: Flow<NotificationsEffect> = asks.receiveAsFlow()

    val state: StateFlow<NotificationsUiState> =
        combine(card.state, picker, reminders.choice, permissions, ::NotificationsUiState)
            .onStart { card.load() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                NotificationsUiState(card.state.value, picker.value, permissions = permissions.value),
            )

    fun onEvent(event: NotificationsEvent) {
        when (event) {
            is NotificationsEvent.Toggle -> card.edit { event.switch.set(it, event.on) }
            is NotificationsEvent.PickHour -> {
                card.edit {
                    when (event.which) {
                        NotificationPicker.BriefingHour -> it.copy(briefingHour = event.hour)
                        else -> it.copy(eveningHour = event.hour)
                    }
                }
                open(null)
            }
            is NotificationsEvent.PickCadence -> {
                card.edit { it.copy(statsDigestCadence = event.cadence) }
                open(null)
            }
            is NotificationsEvent.PickTime -> {
                val wire = ClockTime.wire(event.time)
                card.edit {
                    if (event.which == NotificationPicker.QuietStart) it.copy(quietStart = wire)
                    else it.copy(quietEnd = wire)
                }
                open(null)
            }
            is NotificationsEvent.PhotoEvery -> card.edit { it.copy(photoEveryDays = event.days.coerceIn(EVERY_DAYS)) }
            is NotificationsEvent.PhotoRemindAfter ->
                card.edit { it.copy(photoReminderDays = event.days.coerceIn(REMIND_DAYS)) }
            is NotificationsEvent.Open -> open(event.picker)
            NotificationsEvent.Close -> open(null)
            NotificationsEvent.Save ->
                if (NotificationsUiState(card.state.value).canSave) card.save({ saveSettings(it) })
            NotificationsEvent.Retry -> card.load()
            is NotificationsEvent.Remind -> remind(event)
            NotificationsEvent.InFront -> permissions.value = access.read()
            NotificationsEvent.AllowNotifications -> asks.trySend(NotificationsEffect.AllowNotifications)
            NotificationsEvent.AllowExact -> asks.trySend(NotificationsEffect.OpenExactAlarms)
        }
    }

    /** Kept at once, without Save: it is this phone's, not the server's. */
    private fun remind(event: NotificationsEvent.Remind) {
        open(null)
        val before = state.value.reminders
        val choice = ReminderChoice(event.on ?: before.enabled, event.leadMinutes ?: before.leadMinutes)
        if (choice == before) return
        viewModelScope.launch { chooseReminders(choice) }
        if (choice.enabled && !before.enabled && !access.read().notifications) {
            asks.trySend(NotificationsEffect.AskNotifications)
        }
    }

    private fun open(which: NotificationPicker?) {
        picker.value = which
    }

    companion object {
        /** iOS's steppers: a photo every 1 to 90 days, a reminder 0 to 30 days after. */
        val EVERY_DAYS: IntRange = 1..90
        val REMIND_DAYS: IntRange = 0..30

        /** How many minutes before a workout its reminder can come (iOS). */
        val LEADS: List<Int> = listOf(0, 5, 10, 15, 30, 60)
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** The settings card, and which of its pickers (a menu or the time dialog) is open. */
data class NotificationsUiState(
    val settings: Editable<NotificationSettings> = Editable(),
    val picker: NotificationPicker? = null,
    val reminders: ReminderChoice = ReminderChoice(),
    val permissions: ReminderPermissions = ReminderPermissions(),
) {
    /** A cadence this build does not know is never sent back: Save waits until one is picked. */
    val needsCadence: Boolean
        get() = settings.value?.statsDigestCadence == StatsDigestCadence.Unknown

    val canSave: Boolean
        get() = settings.hasChanges && !needsCadence && !settings.saving

    val quietStart: LocalTime
        get() = ClockTime.clockTimeOf(settings.value?.quietStart.orEmpty())

    val quietEnd: LocalTime
        get() = ClockTime.clockTimeOf(settings.value?.quietEnd.orEmpty())
}

enum class NotificationPicker {
    BriefingHour,
    EveningHour,
    StatsDigest,
    QuietStart,
    QuietEnd,
    ReminderLead,
}

/**
 * Each switch on the page. The two coach switches are null from a server that predates them: shown on (iOS), and sent
 * only once set.
 */
enum class NotificationSwitch {
    MissedCheckIn,
    GoalDeadlines,
    TrainingReminders,
    CoachActivity,
    CoachCheckIns,
    CoachAdjustsTraining,
    DailyBriefing,
    WeeklyReport,
    EveningReflection,
    QuietHours,
    PhotoAsk;

    fun isOn(settings: NotificationSettings): Boolean =
        when (this) {
            MissedCheckIn -> settings.nudgeMissedCheckIn
            GoalDeadlines -> settings.nudgeGoalDeadline
            TrainingReminders -> settings.trainingReminders
            CoachActivity -> settings.coachActivity
            CoachCheckIns -> settings.coachCheckIns ?: true
            CoachAdjustsTraining -> settings.coachAdjustsTraining ?: true
            DailyBriefing -> settings.dailyBriefingAuto
            WeeklyReport -> settings.weeklyReportAuto
            EveningReflection -> settings.eveningReflection
            QuietHours -> settings.quietHoursEnabled
            PhotoAsk -> settings.photoAskEnabled
        }

    fun set(settings: NotificationSettings, on: Boolean): NotificationSettings =
        when (this) {
            MissedCheckIn -> settings.copy(nudgeMissedCheckIn = on)
            GoalDeadlines -> settings.copy(nudgeGoalDeadline = on)
            TrainingReminders -> settings.copy(trainingReminders = on)
            CoachActivity -> settings.copy(coachActivity = on)
            CoachCheckIns -> settings.copy(coachCheckIns = on)
            CoachAdjustsTraining -> settings.copy(coachAdjustsTraining = on)
            DailyBriefing -> settings.copy(dailyBriefingAuto = on)
            WeeklyReport -> settings.copy(weeklyReportAuto = on)
            EveningReflection -> settings.copy(eveningReflection = on)
            QuietHours -> settings.copy(quietHoursEnabled = on)
            PhotoAsk -> settings.copy(photoAskEnabled = on)
        }
}

sealed interface NotificationsEvent {
    data class Toggle(val switch: NotificationSwitch, val on: Boolean) : NotificationsEvent

    /** [which] is [NotificationPicker.BriefingHour] or [NotificationPicker.EveningHour]. */
    data class PickHour(val which: NotificationPicker, val hour: Int) : NotificationsEvent

    data class PickCadence(val cadence: StatsDigestCadence) : NotificationsEvent

    /** [which] is [NotificationPicker.QuietStart] or [NotificationPicker.QuietEnd]. */
    data class PickTime(val which: NotificationPicker, val time: LocalTime) : NotificationsEvent

    data class PhotoEvery(val days: Int) : NotificationsEvent

    data class PhotoRemindAfter(val days: Int) : NotificationsEvent

    data class Open(val picker: NotificationPicker) : NotificationsEvent

    data object Close : NotificationsEvent

    data object Save : NotificationsEvent

    data object Retry : NotificationsEvent

    /** Before each workout: on or off, or how early. What is null stays as it is. */
    data class Remind(val on: Boolean? = null, val leadMinutes: Int? = null) : NotificationsEvent

    /** The page came to the front, perhaps back from the system's settings. */
    data object InFront : NotificationsEvent

    data object AllowNotifications : NotificationsEvent

    data object AllowExact : NotificationsEvent
}

/** What only the system can give. */
sealed interface NotificationsEffect {
    /** The system's question, where it still asks it. */
    data object AskNotifications : NotificationsEffect

    /** The question, or the system's settings where it is not asked any more. */
    data object AllowNotifications : NotificationsEffect

    data object OpenExactAlarms : NotificationsEffect
}
