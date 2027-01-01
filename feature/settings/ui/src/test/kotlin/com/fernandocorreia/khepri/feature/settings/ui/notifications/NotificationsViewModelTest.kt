package com.fernandocorreia.khepri.feature.settings.ui.notifications

import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderPermissions
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeReminders
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.domain.usecase.ChooseReminders
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadNotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveNotificationSettings
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class NotificationsViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeSettingsRepository()
    private val watching = CoroutineScope(SupervisorJob())
    private val reminders = FakeReminders()
    private var allowed = ReminderPermissions()
    private var plansRead = 0

    private fun build() =
        NotificationsViewModel(
                LoadNotificationSettings(repository),
                SaveNotificationSettings(repository, immediateAccountWrites()),
                reminders,
                ChooseReminders(reminders, { plansRead++ }, immediateAccountWrites()),
                { allowed },
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    private fun NotificationsViewModel.send(event: NotificationsEvent) {
        onEvent(event)
        settle()
    }

    @AfterEach fun stop() = watching.cancel()

    private fun NotificationsViewModel.asked(): List<NotificationsEffect> {
        val seen = mutableListOf<NotificationsEffect>()
        val job = watching.launch(main.dispatcher) { effects.toList(seen) }
        settle()
        job.cancel()
        return seen
    }

    @Test
    fun `workout reminders are kept at once, and Save has nothing to do with them`() {
        val model = build()
        settle()
        assertEquals(ReminderChoice(), model.state.value.reminders)
        model.send(NotificationsEvent.Open(NotificationPicker.ReminderLead))
        model.send(NotificationsEvent.Remind(leadMinutes = 30))
        assertEquals(ReminderChoice(enabled = true, leadMinutes = 30), reminders.choice.value)
        assertNull(model.state.value.picker)
        model.send(NotificationsEvent.Remind(on = false))
        assertEquals(ReminderChoice(enabled = false, leadMinutes = 30), model.state.value.reminders)
        assertFalse(model.state.value.canSave)
        assertEquals(1, plansRead)
        assertEquals(emptyList<Any>(), repository.sent)
        assertEquals(emptyList<NotificationsEffect>(), model.asked())
    }

    @Test
    fun `switching reminders on with notifications off asks for them, and the answer shows on coming back`() {
        allowed = ReminderPermissions(notifications = false)
        reminders.choice.value = ReminderChoice(enabled = false)
        val model = build()
        settle()
        assertFalse(model.state.value.permissions.notifications)
        model.send(NotificationsEvent.Remind(on = true))
        assertEquals(listOf<NotificationsEffect>(NotificationsEffect.AskNotifications), model.asked())
        assertTrue(reminders.choice.value.enabled)
        model.send(NotificationsEvent.AllowNotifications)
        assertEquals(listOf<NotificationsEffect>(NotificationsEffect.AllowNotifications), model.asked())
        allowed = ReminderPermissions(exact = false)
        model.send(NotificationsEvent.InFront)
        assertEquals(allowed, model.state.value.permissions)
        model.send(NotificationsEvent.AllowExact)
        assertEquals(listOf<NotificationsEffect>(NotificationsEffect.OpenExactAlarms), model.asked())
    }

    @Test
    fun `a saved edit sends the whole card, coach switches it never touched still absent`() {
        val model = build()
        settle()
        model.send(NotificationsEvent.Toggle(NotificationSwitch.CoachActivity, true))
        assertTrue(model.state.value.canSave)
        model.send(NotificationsEvent.Save)
        val sent = repository.sent.single() as NotificationSettings
        assertTrue(sent.coachActivity)
        assertNull(sent.coachCheckIns)
        assertEquals(false, sent.coachAdjustsTraining)
        assertFalse(model.state.value.settings.hasChanges)
    }

    @Test
    fun `a coach switch the server never sent shows on and is sent once set`() {
        val model = build()
        settle()
        val settings = requireNotNull(model.state.value.settings.value)
        assertTrue(NotificationSwitch.CoachCheckIns.isOn(settings))
        model.send(NotificationsEvent.Toggle(NotificationSwitch.CoachCheckIns, false))
        model.send(NotificationsEvent.Save)
        assertEquals(false, repository.notifications.coachCheckIns)
    }

    @Test
    fun `a quiet-hours bound picked in the dialog goes on the wire as HH colon mm and closes the dialog`() {
        val model = build()
        settle()
        model.send(NotificationsEvent.Open(NotificationPicker.QuietEnd))
        assertEquals(NotificationPicker.QuietEnd, model.state.value.picker)
        model.send(NotificationsEvent.PickTime(NotificationPicker.QuietEnd, LocalTime.of(6, 5)))
        assertEquals("06:05", model.state.value.settings.value?.quietEnd)
        assertEquals(LocalTime.of(6, 5), model.state.value.quietEnd)
        assertNull(model.state.value.picker)
    }

    @Test
    fun `coming back to the page reloads it under unsaved edits, which stay`() {
        val model = build()
        settle()
        model.send(NotificationsEvent.Toggle(NotificationSwitch.CoachActivity, true))
        watching.coroutineContext.cancelChildren()
        main.dispatcher.scheduler.advanceTimeBy(6_000)
        repository.notifications = repository.notifications.copy(weeklyReportAuto = false)
        watching.launch(main.dispatcher) { model.state.collect {} }
        settle()
        assertEquals(2, repository.loads)
        val shown = requireNotNull(model.state.value.settings.value)
        assertTrue(shown.coachActivity)
        assertTrue(shown.weeklyReportAuto)
        assertFalse(requireNotNull(model.state.value.settings.saved).weeklyReportAuto)
        assertTrue(model.state.value.canSave)
    }

    @Test
    fun `hours, cadence and steppers edit the card, steppers within iOS's ranges`() {
        val model = build()
        settle()
        model.send(NotificationsEvent.PickHour(NotificationPicker.BriefingHour, 6))
        model.send(NotificationsEvent.PickHour(NotificationPicker.EveningHour, 20))
        model.send(NotificationsEvent.PickCadence(StatsDigestCadence.Monthly))
        model.send(NotificationsEvent.PhotoEvery(91))
        model.send(NotificationsEvent.PhotoRemindAfter(-1))
        val settings = requireNotNull(model.state.value.settings.value)
        assertEquals(6, settings.briefingHour)
        assertEquals(20, settings.eveningHour)
        assertEquals(StatsDigestCadence.Monthly, settings.statsDigestCadence)
        assertEquals(90, settings.photoEveryDays)
        assertEquals(0, settings.photoReminderDays)
    }

    @Test
    fun `a cadence this build does not know keeps Save off until one is picked`() {
        repository.notifications = repository.notifications.copy(statsDigestCadence = StatsDigestCadence.Unknown)
        val model = build()
        settle()
        model.send(NotificationsEvent.Toggle(NotificationSwitch.WeeklyReport, false))
        assertTrue(model.state.value.needsCadence)
        assertFalse(model.state.value.canSave)
        model.send(NotificationsEvent.Save)
        assertEquals(emptyList<Any>(), repository.sent)
        model.send(NotificationsEvent.PickCadence(StatsDigestCadence.Off))
        assertTrue(model.state.value.canSave)
    }

    @Test
    fun `a refused save keeps the edit on screen and says why`() {
        val model = build()
        settle()
        val refused = AppError.Server(status = 500, message = "Try later.", code = null)
        repository.saveFailure = Outcome.Err(refused)
        model.send(NotificationsEvent.Toggle(NotificationSwitch.QuietHours, false))
        model.send(NotificationsEvent.Save)
        assertEquals(false, model.state.value.settings.value?.quietHoursEnabled)
        assertEquals(refused, model.state.value.settings.error)
        assertTrue(model.state.value.canSave)
    }
}
