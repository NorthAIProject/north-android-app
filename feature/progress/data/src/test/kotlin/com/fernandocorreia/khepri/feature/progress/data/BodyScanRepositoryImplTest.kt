package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.endpoint.CalculatorApi
import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.feature.progress.data.repository.BodyScanRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.data.repository.CheckPersonRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BodyScanRepositoryImplTest {
    private val server = ProgressServer()
    private val repository = BodyScanRepositoryImpl(server.retrofit.create(ProgressApi::class.java))
    private val person = CheckPersonRepositoryImpl(server.retrofit.create(CalculatorApi::class.java))
    private val scan = BodyScan("44444444-4444-4444-4444-444444444444", LocalDate.of(2026, 9, 1), ScanMethod.Dexa, 19.8)

    @AfterEach fun stop() = server.close()

    @Test
    fun `scans map their golden, and a kind this build does not know is some other one`() = runTest {
        server.answer(Goldens.file("body_scans"))
        assertEquals(listOf(scan), repository.scans().value())
        assertEquals("GET /api/v1/progress/scans", server.sent())
        server.answer(
            Goldens.file("body_scans") { it.editFirst("scans") { s -> s.with("method", JsonPrimitive("x")) } }
        )
        assertEquals(listOf(scan.copy(method = ScanMethod.Other)), repository.scans().value())
    }

    @Test
    fun `a scan is added and deleted, and both answer with the rest`() = runTest {
        server.answer(Goldens.file("body_scans"), 201)
        assertEquals(listOf(scan), repository.add(LocalDate.of(2026, 9, 1), ScanMethod.BodPod, 19.8).value())
        assertEquals(
            """POST /api/v1/progress/scans {"method":"bod_pod","bodyFatPct":19.8,"scannedOn":"2026-09-01"}""",
            server.sent(),
        )
        server.answer("""{"scans":[]}""")
        assertEquals(emptyList<BodyScan>(), repository.delete("s1").value())
        assertEquals("DELETE /api/v1/progress/scans/s1", server.sent())
    }

    @Test
    fun `the person on file is the calculator's, with an age that is known and adult or a reason why not`() = runTest {
        server.answer(Goldens.file("calculator"))
        assertEquals(CheckPerson(72.0, 175.0, EquationProfile.Female), person.person().value())
        server.answer(
            Goldens.file("calculator") { it.edit("biometrics") { body -> body.with("ageYears", JsonPrimitive(17)) } }
        )
        assertEquals(AgeGate.Under18, person.person().value().ageGate)
        server.answer(Goldens.file("calculator") { JsonObject(it - "biometrics") })
        assertEquals(CheckPerson(ageGate = AgeGate.BirthDate), person.person().value())
    }
}
