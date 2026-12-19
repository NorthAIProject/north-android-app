package com.fernandocorreia.khepri.feature.settings.ui.coaching

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingPreset
import com.fernandocorreia.khepri.feature.settings.domain.model.CoachingTone
import com.fernandocorreia.khepri.feature.settings.domain.usecase.LoadProfile
import com.fernandocorreia.khepri.feature.settings.domain.usecase.SaveProfile
import com.fernandocorreia.khepri.feature.settings.ui.FakeSettingsRepository
import com.fernandocorreia.khepri.feature.settings.ui.sampleProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class CoachingStyleViewModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    private val repository = FakeSettingsRepository()
    private val watching = CoroutineScope(SupervisorJob())
    private val saved = SavedStateHandle()

    private fun build() =
        CoachingStyleViewModel(
                LoadProfile(repository),
                SaveProfile(repository, FakeDataChangeBus(), immediateAccountWrites()),
                saved,
            )
            .also { model -> watching.launch(main.dispatcher) { model.state.collect {} } }

    private fun settle() = main.dispatcher.scheduler.runCurrent()

    @AfterEach fun stop() = watching.cancel()

    @Test
    fun `a preset stores its English wording and never shows it in the free text`() {
        val model = build()
        settle()
        model.onEvent(CoachingStyleEvent.PickPreset(CoachingPreset.Socratic))
        settle()
        assertEquals(CoachingPreset.Socratic, model.state.value.preset)
        assertEquals("", model.state.value.ownWords)
        model.onEvent(CoachingStyleEvent.Save)
        settle()
        assertEquals("Ask questions. Help me think it through.", repository.profile.coachingStyle)
    }

    @Test
    fun `own words replace the preset and keep the tone`() {
        repository.profile = sampleProfile.copy(coachingStyle = CoachingPreset.Direct.wireDetail)
        val model = build()
        settle()
        model.onEvent(CoachingStyleEvent.StyleChanged("Short answers, please."))
        settle()
        model.onEvent(CoachingStyleEvent.PickTone(CoachingTone.ToughLove))
        settle()
        assertNull(model.state.value.preset)
        assertEquals("Short answers, please.", model.state.value.ownWords)
        model.onEvent(CoachingStyleEvent.Save)
        settle()
        assertEquals(
            sampleProfile.copy(coachingStyle = "Short answers, please.", coachingTone = CoachingTone.ToughLove),
            repository.profile,
        )
    }

    @Test
    fun `a tone this build does not know shows nothing picked and keeps Save off until one is`() {
        repository.profile = sampleProfile.copy(coachingTone = CoachingTone.Unknown)
        val model = build()
        settle()
        model.onEvent(CoachingStyleEvent.PickPreset(CoachingPreset.Direct))
        settle()
        assertTrue(model.state.value.needsTone)
        assertFalse(model.state.value.canSave)
        model.onEvent(CoachingStyleEvent.Save)
        settle()
        assertEquals(emptyList<Any>(), repository.sent)
        model.onEvent(CoachingStyleEvent.PickTone(CoachingTone.Warm))
        settle()
        assertTrue(model.state.value.canSave)
    }

    @Test
    fun `an unsaved choice survives process death`() {
        build().also { settle() }.onEvent(CoachingStyleEvent.PickTone(CoachingTone.Analytical))
        settle()
        val restored = build()
        settle()
        assertEquals(CoachingTone.Analytical, restored.state.value.profile.value?.coachingTone)
        assertTrue(restored.state.value.canSave)
    }

    @Test
    fun `a stored save lets its drafts go`() {
        val model = build()
        settle()
        model.onEvent(CoachingStyleEvent.PickPreset(CoachingPreset.Supportive))
        model.onEvent(CoachingStyleEvent.PickTone(CoachingTone.Warm))
        model.onEvent(CoachingStyleEvent.Save)
        settle()
        assertNull(saved.get<String>("coaching-style"))
        assertNull(saved.get<String>("coaching-tone"))
        assertFalse(model.state.value.profile.hasChanges)
    }
}
