package com.fernandocorreia.khepri.feature.onboarding.domain

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.FinishOnboarding
import com.fernandocorreia.khepri.feature.onboarding.domain.usecase.SubmitOnboarding
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SubmitOnboardingTest {
    private val repository = FakeOnboardingRepository()
    private val gateway = FakeOnboardingGateway()
    private val bus = FakeDataChangeBus()
    private val submit = SubmitOnboarding(repository, bus, gateway, immediateAccountWrites())

    @Test
    fun `saved answers reload goals and profile and are remembered`() = runTest {
        assertEquals(Outcome.Ok(Unit), submit("u1", WizardDraft(goal = "Run")))
        assertEquals(listOf(WizardDraft(goal = "Run")), repository.submits)
        assertEquals(listOf(DataScope.Goals, DataScope.Profile), bus.emitted)
        assertEquals(listOf("saved:u1"), gateway.journal)
    }

    @Test
    fun `refused answers change nothing`() = runTest {
        val refused =
            Outcome.Err(AppError.FieldValidation("Check the fields.", mapOf("goal_title" to "Name one goal.")))
        repository.answer = refused
        assertEquals(refused, submit("u1", WizardDraft()))
        assertEquals(emptyList<DataScope>(), bus.emitted)
        assertEquals(emptyList<String>(), gateway.journal)
    }

    @Test
    fun `finishing drops the draft before the tabs open`() = runTest {
        repository.drafts["u1"] = WizardDraft()
        FinishOnboarding(repository, FakeOnboardingGateway(journal = repository.journal))("u1")
        assertEquals(listOf("clear:u1", "done:u1"), repository.journal)
        assertEquals(emptyMap<String, WizardDraft>(), repository.drafts)
    }
}
