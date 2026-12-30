package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.data.repository.FitnessBodyRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.CalorieGoal
import com.fernandocorreia.khepri.feature.progress.domain.model.FitnessBody
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FitnessBodyRepositoryImplTest {
    private val server = ProgressServer()
    private val repository = FitnessBodyRepositoryImpl(server.retrofit.create(CalculatorApi::class.java))

    @AfterEach fun stop() = server.close()

    @Test
    fun `the calculator's golden maps to weight, age, sex and goal`() = runTest {
        server.answer(Goldens.file("calculator"))
        assertEquals(
            FitnessBody(
                weightKg = 72.0,
                born = LocalDate.of(1990, 5, 1),
                sex = "female",
                goal = CalorieGoal("maintenance", calories = 2_274.0, proteinG = 142.0),
            ),
            repository.body().value(),
        )
        assertEquals("GET /api/v1/calculator", server.sent())
    }

    @Test
    fun `nothing logged yet is an empty body, not a failure`() = runTest {
        server.answer(Goldens.file("calculator") { it.with("biometrics", JsonNull).with("goal", JsonNull) })
        assertEquals(FitnessBody(), repository.body().value())
    }

    @Test
    fun `a refusal is an error`() = runTest {
        server.answer("""{"error":{"code":"internal","message":"no"}}""", code = 500)
        assertTrue(repository.body() is Outcome.Err)
    }
}
