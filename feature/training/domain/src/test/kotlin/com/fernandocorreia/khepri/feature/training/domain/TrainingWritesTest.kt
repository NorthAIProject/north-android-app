package com.fernandocorreia.khepri.feature.training.domain

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.repository.IntakeRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import com.fernandocorreia.khepri.feature.training.domain.usecase.CreatePlan
import com.fernandocorreia.khepri.feature.training.domain.usecase.EditPlan
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TrainingWritesTest {
    private val bus = FakeDataChangeBus()
    private val offline = Outcome.Err(AppError.Network(interrupted = false))

    @Test
    fun `only an edit that changed the plan is announced`() = runTest {
        var answer: Outcome<Boolean> = Outcome.Ok(false)
        val edit = EditPlan(Edits { answer }, immediateAccountWrites(), bus)
        edit("v1", PlanEdit.Remove(0, 0))
        answer = offline
        assertEquals(offline, edit("v1", PlanEdit.Remove(0, 0)))
        assertEquals(emptyList<DataScope>(), bus.emitted)
        answer = Outcome.Ok(true)
        edit("v1", PlanEdit.Remove(0, 0))
        assertEquals(listOf(DataScope.Training), bus.emitted)
    }

    @Test
    fun `building a plan holds a grace and is announced when it worked`() = runTest {
        val graces = mutableListOf<String>()
        val grace =
            object : BackgroundGrace {
                override suspend fun <T> run(name: String, work: suspend () -> T): T {
                    graces += name
                    return work()
                }

                override fun heldSince(since: Instant) = false
            }
        var answer: Outcome<Unit> = offline
        val intake =
            object : IntakeRepository {
                override suspend fun latest(): Outcome<TrainingIntake?> = Outcome.Ok(null)

                override suspend fun create(intake: TrainingIntake): Outcome<Unit> = answer
            }
        val create = CreatePlan(intake, immediateAccountWrites(), grace, bus)
        create(TrainingIntake("Get strong", "beginner", 3, 45))
        assertEquals(emptyList<DataScope>(), bus.emitted)
        answer = Outcome.Ok(Unit)
        create(TrainingIntake("Get strong", "beginner", 3, 45))
        assertEquals(listOf(DataScope.Training), bus.emitted)
        assertEquals(listOf(GraceNames.PLAN_CREATE, GraceNames.PLAN_CREATE), graces)
    }

    private class Edits(private val answer: () -> Outcome<Boolean>) : TrainingRepository {
        override fun observe(): Flow<Cached<Training>?> = emptyFlow()

        override suspend fun refresh(): Outcome<Unit> = Outcome.Ok(Unit)

        override suspend fun loadPlan(planId: String): Outcome<Unit> = Outcome.Ok(Unit)

        override suspend fun follow(planId: String): Outcome<Unit> = Outcome.Ok(Unit)

        override suspend fun edit(version: String, change: PlanEdit): Outcome<Boolean> = answer()
    }
}
