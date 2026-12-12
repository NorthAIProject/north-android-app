package com.fernandocorreia.khepri.feature.onboarding.domain

import com.fernandocorreia.khepri.feature.onboarding.domain.model.CoachingStyle
import com.fernandocorreia.khepri.feature.onboarding.domain.model.FocusArea
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardDraft
import com.fernandocorreia.khepri.feature.onboarding.domain.model.WizardStep
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WizardDraftTest {
    @Test
    fun `each step waits for its answer`() {
        assertTrue(WizardDraft(step = WizardStep.Welcome).canContinue)
        assertFalse(WizardDraft(step = WizardStep.FocusAreas).canContinue)
        assertTrue(WizardDraft(step = WizardStep.FocusAreas, focusAreas = listOf(FocusArea.Fitness)).canContinue)
        assertFalse(WizardDraft(step = WizardStep.CoachingStyle).canContinue)
        assertTrue(WizardDraft(step = WizardStep.CoachingStyle, coachingStyle = CoachingStyle.Direct).canContinue)
        assertFalse(WizardDraft(step = WizardStep.FirstGoal, goal = "   ").canContinue)
        assertTrue(WizardDraft(step = WizardStep.FirstGoal, goal = "Run a half marathon").canContinue)
        assertTrue(WizardDraft(step = WizardStep.Health).canContinue)
        assertTrue(WizardDraft(step = WizardStep.Notifications).canContinue)
    }

    @Test
    fun `a custom style needs eight characters, as the server does`() {
        val custom = WizardDraft(step = WizardStep.CoachingStyle, coachingStyle = CoachingStyle.Custom)
        assertFalse(custom.copy(customStyle = "short").canContinue)
        assertFalse(custom.copy(customStyle = "  seven!  ").canContinue)
        assertFalse(custom.copy(customStyle = " 1234567 ").canContinue)
        assertTrue(custom.copy(customStyle = " 12345678 ").canContinue)
        assertTrue(custom.copy(customStyle = "blunt, but ask first").canContinue)
    }

    @Test
    fun `back stops at Health once the answers are with the server`() {
        assertNull(WizardDraft(step = WizardStep.Welcome).previous)
        assertEquals(WizardStep.FirstGoal, WizardDraft(step = WizardStep.Health).previous)
        assertNull(WizardDraft(step = WizardStep.Health, submitted = true).previous)
        assertEquals(WizardStep.Health, WizardDraft(step = WizardStep.Notifications, submitted = true).previous)
        assertNull(WizardDraft(step = WizardStep.Notifications).next)
        assertEquals(WizardStep.FocusAreas, WizardDraft().next)
    }

    @Test
    fun `a server field error names the step that asks for it`() {
        assertEquals(WizardStep.FocusAreas, WizardStep.forField("focus_areas"))
        assertEquals(WizardStep.CoachingStyle, WizardStep.forField("coaching_style"))
        assertEquals(WizardStep.FirstGoal, WizardStep.forField("goal_title"))
        assertNull(WizardStep.forField("timezone"))
    }
}
