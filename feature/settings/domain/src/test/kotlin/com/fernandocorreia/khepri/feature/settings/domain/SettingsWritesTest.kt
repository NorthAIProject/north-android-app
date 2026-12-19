package com.fernandocorreia.khepri.feature.settings.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.Preferences
import com.fernandocorreia.khepri.feature.settings.domain.model.UnitsSystem
import com.fernandocorreia.khepri.feature.settings.domain.usecase.DeleteAccount
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveDiets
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
    fun `deleting the account sends the typed email and announces nothing`() = runTest {
        assertEquals(Outcome.Ok(Unit), DeleteAccount(repository, writes)("ana@example.com"))
        assertEquals(listOf("deleteAccount"), repository.calls)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }
}
