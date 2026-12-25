package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.endpoint.GoalsApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.data.repository.GoalRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.GOAL_CATEGORIES
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalMilestone
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalNote
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GoalRepositoryImplTest {
    private val server = ProgressServer()
    private val repository = GoalRepositoryImpl(server.retrofit.create(GoalsApi::class.java))
    private val marathon =
        Goal(
            id = "b2b2b2b2-b2b2-b2b2-b2b2-b2b2b2b2b2b2",
            title = "Run a half marathon",
            category = "fitness",
            status = GoalStatus.Active,
            due = LocalDate.of(2026, 12, 6),
            milestonesDone = 1,
            milestonesTotal = 2,
        )

    @AfterEach fun stop() = server.close()

    @Test
    fun `the list maps its golden, whose areas are the ones the app knows`() = runTest {
        server.answer(Goldens.file("goals"))
        assertEquals(listOf(marathon), repository.goals().value())
        assertEquals("GET /api/v1/goals", server.sent())
        var categories = emptyList<String>()
        Goldens.file("goals") { list ->
            categories = list.getValue("categories").jsonArray.map { it.jsonPrimitive.content }
            list
        }
        assertEquals(categories, GOAL_CATEGORIES)
    }

    @Test
    fun `a goal maps its golden, milestones and notes with it`() = runTest {
        server.answer(Goldens.file("goal"))
        val detail = repository.goal("g1").value()
        assertEquals("GET /api/v1/goals/g1", server.sent())
        assertEquals(marathon, detail.goal)
        assertEquals("Prove I can keep a plan for three months.", detail.motivation)
        assertEquals("Finish under 2:10.", detail.success)
        assertEquals(
            listOf(
                GoalMilestone("c3c3c3c3-c3c3-c3c3-c3c3-c3c3c3c3c3c3", "Run 10 km", done = true),
                GoalMilestone(
                    "d4d4d4d4-d4d4-d4d4-d4d4-d4d4d4d4d4d4",
                    "Run 16 km",
                    done = false,
                    LocalDate.of(2026, 11, 1),
                ),
            ),
            detail.milestones,
        )
        val written = Instant.parse("2026-09-11T08:00:00Z")
        assertEquals(
            listOf(GoalNote("a1a1a1a1-a1a1-a1a1-a1a1-a1a1a1a1a1a1", "Ran 12 km, felt easy.", 40, written)),
            detail.notes,
        )
    }

    @Test
    fun `a status this build does not know and a day it cannot read keep the goal`() = runTest {
        server.answer(
            Goldens.file("goal") {
                it.with("status", JsonPrimitive("dreaming")).with("targetDate", JsonPrimitive("soon"))
            }
        )
        val goal = repository.goal("g1").value().goal
        assertEquals(GoalStatus.Other, goal.status)
        assertNull(goal.due)
    }

    @Test
    fun `a deadline travels as a calendar day, and none is left out`() = runTest {
        server.answer(Goldens.file("goal"), code = 201)
        repository.create(GoalDraft("Run", "Why", "How", "fitness", LocalDate.of(2026, 12, 6)))
        assertEquals(
            "POST /api/v1/goals {\"title\":\"Run\",\"motivation\":\"Why\",\"success\":\"How\"," +
                "\"category\":\"fitness\",\"targetDate\":\"2026-12-06\"}",
            server.sent(),
        )
        server.answer(Goldens.file("goal"))
        repository.update("g1", GoalDraft("Read more"))
        assertEquals(
            "PUT /api/v1/goals/g1 {\"title\":\"Read more\",\"motivation\":\"\",\"success\":\"\"," +
                "\"category\":\"personal\"}",
            server.sent(),
        )
    }

    @Test
    fun `each change calls its own path with only what it changes`() = runTest {
        val milestone = "{\"id\":\"m1\",\"title\":\"Run 10 km\",\"status\":\"open\"}"
        val note = "{\"id\":\"n1\",\"note\":\"Ran\",\"createdAt\":\"2026-09-11T08:00:00Z\"}"
        val calls =
            listOf(
                Triple(
                    GoalChange.SetStatus(GoalStatus.Achieved),
                    Goldens.file("goal"),
                    "PUT /api/v1/goals/g1/status {\"status\":\"achieved\"}",
                ),
                Triple(
                    GoalChange.AddMilestone(" Run 10 km "),
                    milestone,
                    "POST /api/v1/goals/g1/milestones {\"title\":\"Run 10 km\"}",
                ),
                Triple(
                    GoalChange.MarkMilestone("m1", done = true),
                    milestone,
                    "PUT /api/v1/goals/g1/milestones/m1/status {\"status\":\"completed\"}",
                ),
                Triple(
                    GoalChange.MarkMilestone("m1", done = false),
                    milestone,
                    "PUT /api/v1/goals/g1/milestones/m1/status {\"status\":\"open\"}",
                ),
                Triple(
                    GoalChange.EditMilestone("m1", "Run 12 km", LocalDate.of(2026, 11, 1)),
                    milestone,
                    "PUT /api/v1/goals/g1/milestones/m1 {\"title\":\"Run 12 km\",\"targetDate\":\"2026-11-01\"}",
                ),
                Triple(
                    GoalChange.EditMilestone("m1", "Run 12 km", due = null),
                    milestone,
                    "PUT /api/v1/goals/g1/milestones/m1 {\"title\":\"Run 12 km\"}",
                ),
                Triple(
                    GoalChange.AddNote("Ran", progress = 40),
                    note,
                    "POST /api/v1/goals/g1/updates {\"note\":\"Ran\",\"progress\":40}",
                ),
                Triple(
                    GoalChange.AddNote("Ran", progress = null),
                    note,
                    "POST /api/v1/goals/g1/updates {\"note\":\"Ran\"}",
                ),
            )
        calls.forEach { (change, answer, sent) ->
            server.answer(answer)
            assertEquals(Outcome.Ok(Unit), repository.change("g1", change))
            assertEquals(sent, server.sent())
        }
    }

    @Test
    fun `the deletes take their 204, and a refusal is told`() = runTest {
        server.answer("", code = 204)
        assertEquals(Outcome.Ok(Unit), repository.change("g1", GoalChange.DeleteMilestone("m1")))
        assertEquals("DELETE /api/v1/goals/g1/milestones/m1", server.sent())
        server.answer("", code = 204)
        assertEquals(Outcome.Ok(Unit), repository.delete("g1"))
        assertEquals("DELETE /api/v1/goals/g1", server.sent())
        server.answer("{}", code = 404)
        assertTrue((repository.delete("g1") as Outcome.Err).error is AppError.NotFound)
    }
}
