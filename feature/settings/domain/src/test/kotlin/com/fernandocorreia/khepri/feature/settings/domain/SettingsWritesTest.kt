package com.fernandocorreia.khepri.feature.settings.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.AiKey
import com.fernandocorreia.khepri.feature.settings.domain.model.NotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.StatsDigestCadence
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DeleteAccount
import com.fernandocorreia.khepri.feature.settings.domain.usecase.RemoveAiKey
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveAiKey
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveDiets
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveNotificationSettings
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SavePreferences
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SettingsWritesTest {
    private val bus = FakeDataChangeBus()
    private val repository = FakeSettingsRepository()
    private val writes = immediateAccountWrites()

    @Test
    fun `a saved profile or units reload the profile once each, and diets reload nutrition`() = runTest {
        SaveProfile(repository, bus, writes)(sampleProfile)
        SavePreferences(repository, bus, writes)(Preferences(UnitsSystem.Imperial, "general", "balanced"))
        SaveDiets(repository, bus, writes)(listOf("d1"))
        assertEquals(listOf(DataScope.Profile, DataScope.Profile, DataScope.Nutrition), bus.emitted)
    }

    @Test
    fun `a failed save reloads nothing`() = runTest {
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        SaveProfile(repository, bus, writes)(sampleProfile)
        SaveDiets(repository, bus, writes)(emptyList())
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `deleting the account sends the typed email, then signs out, and announces nothing`() = runTest {
        var signOuts = 0
        assertEquals(Outcome.Ok(Unit), DeleteAccount(repository, writes) { signOuts++ }("ana@example.com"))
        assertEquals(listOf("deleteAccount"), repository.calls)
        assertEquals(1, signOuts)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `a delete the server refuses keeps the account signed in`() = runTest {
        var signOuts = 0
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        DeleteAccount(repository, writes) { signOuts++ }("ana@example.com")
        assertEquals(0, signOuts)
    }

    @Test
    fun `notification settings announce nothing, as no other screen shows them`() = runTest {
        SaveNotificationSettings(repository, writes)(sampleNotifications)
        assertEquals(listOf("saveNotifications"), repository.calls)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `a saved or removed AI key reloads the profile, and a refused one reloads nothing`() = runTest {
        SaveAiKey(repository, bus, writes)(AiKey("openrouter", "key-under-test", "", ""))
        RemoveAiKey(repository, bus, writes)()
        repository.failure = Outcome.Err(AppError.Network(interrupted = false))
        SaveAiKey(repository, bus, writes)(AiKey("openrouter", "key-under-test", "", ""))
        assertEquals(listOf(DataScope.Profile, DataScope.Profile), bus.emitted)
        assertEquals(listOf("saveAiKey", "removeAiKey", "saveAiKey"), repository.calls)
    }
}

private val sampleNotifications =
    NotificationSettings(
        nudgeMissedCheckIn = true,
        nudgeGoalDeadline = false,
        coachActivity = false,
        trainingReminders = true,
        weeklyReportAuto = false,
        dailyBriefingAuto = false,
        statsDigestCadence = StatsDigestCadence.Weekly,
        quietHoursEnabled = true,
        quietStart = "22:00",
        quietEnd = "07:00",
        photoAskEnabled = true,
        photoEveryDays = 14,
        photoReminderDays = 2,
        briefingHour = 7,
        eveningReflection = true,
        eveningHour = 21,
        coachCheckIns = null,
        coachAdjustsTraining = null,
    )
