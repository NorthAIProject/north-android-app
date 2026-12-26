package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.feature.progress.data.remote.ProgressUploadApi
import com.fernandocorreia.khepri.feature.progress.data.repository.ProgressCheckRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckComparison
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProgressCheckRepositoryImplTest {
    private val server = ProgressServer()
    private val repository =
        ProgressCheckRepositoryImpl(
            server.retrofit.create(ProgressApi::class.java),
            server.retrofit.create(ProgressUploadApi::class.java),
            PickedFileBodies { file, type -> file.uri.toRequestBody(type) },
        )
    private val photos =
        mapOf(
            Pose.Side to PickedFile("side bytes", "photo.jpg", "image/jpeg", 10),
            Pose.Front to PickedFile("front bytes", "photo.jpg", "image/jpeg", 11),
        )
    private val created = """{"check":${first()},"body":${Goldens.file("body_current")}}"""

    private fun first(): String {
        val checks = ApiJson.default.parseToJsonElement(Goldens.file("progress_checks")).jsonObject.getValue("checks")
        return checks.toString().removeSurrounding("[", "]")
    }

    @AfterEach fun stop() = server.close()

    @Test
    fun `the list maps its golden, and a comparison with it`() = runTest {
        val comparison = ApiJson.default.parseToJsonElement(Goldens.file("progress_comparison"))
        server.answer(Goldens.file("progress_checks") { it.with("comparison", comparison) })
        val list = repository.checks().value()
        assertEquals("GET /api/v1/progress/checks", server.sent())
        assertEquals(
            listOf(
                ProgressCheck(
                    id = "88888888-8888-8888-8888-888888888888",
                    measuredOn = LocalDate.of(2026, 10, 15),
                    values =
                        mapOf(
                            Measure.Weight to 100.0,
                            Measure.Waist to 96.0,
                            Measure.Hips to 108.0,
                            Measure.Chest to 104.0,
                        ),
                    assisted = true,
                    photos =
                        mapOf(
                            Pose.Front to
                                CheckPhoto(
                                    "https://storage.test/front.jpg?sig=x",
                                    "99999999-9999-9999-9999-999999999991",
                                ),
                            Pose.Side to
                                CheckPhoto(
                                    "https://storage.test/side.jpg?sig=x",
                                    "99999999-9999-9999-9999-999999999992",
                                ),
                        ),
                )
            ),
            list.checks,
        )
        assertEquals(CheckReminder(Cadence.Weekly, LocalDate.of(2026, 10, 22), due = false), list.reminder)
        assertFalse(list.canCompare)
        assertEquals(
            CheckComparison(
                from = LocalDate.of(2026, 9, 1),
                to = LocalDate.of(2026, 10, 15),
                summary = "The waist looks narrower from the side; little visible change at the hips.",
                clarity = Clarity.Medium,
                limits = "Different light in the first photos.",
                provider = "Anthropic (Claude)",
                stale = true,
            ),
            list.comparison,
        )
    }

    @Test
    fun `a pose and a cadence this build does not know are left out`() = runTest {
        server.answer(
            Goldens.file("progress_checks") { list ->
                list
                    .edit("schedule") { it.with("cadence", JsonPrimitive("yearly")) }
                    .editFirst("checks") { check ->
                        check.editFirst("photos") { it.with("pose", JsonPrimitive("top")) }
                    }
            }
        )
        val list = repository.checks().value()
        assertEquals(null, list.reminder.cadence)
        assertEquals(setOf(Pose.Side), list.checks.single().photos.keys)
    }

    @Test
    fun `a check goes up with its numbers as a field, not a file, and a photo per pose`() = runTest {
        server.answer(created, 201)
        val draft =
            CheckDraft(
                measuredOn = LocalDate.of(2026, 10, 12),
                typed = mapOf(Measure.Weight to "80", Measure.Waist to "85,5"),
                assist = CheckDraft.Assist(Clarity.Medium, "Loose shirt."),
            )
        assertEquals(Outcome.Ok(Unit), repository.save(draft, photos))
        val sent = server.sent()
        assertTrue(sent.startsWith("POST /api/v1/progress/checks "), sent)
        assertTrue("""form-data; name="check"""" + "\r\n" in sent, sent)
        assertTrue(
            """{"measuredOn":"2026-10-12","weightKg":80.0,"waistCm":85.5,"source":"assisted",""" +
                """"assistConfidence":"medium","assistNotes":"Loose shirt."}""" in sent,
            sent,
        )
        assertTrue("""name="front"; filename="front.jpg"""" in sent, sent)
        assertTrue("""name="side"; filename="side.jpg"""" in sent, sent)
        assertTrue(sent.indexOf("front bytes") in 0..sent.indexOf("side bytes"), sent)
        assertFalse("""name="back"""" in sent, sent)
    }

    @Test
    fun `a date nobody picked is left to the server, and typed numbers are the person's`() = runTest {
        server.answer(created, 201)
        repository.save(CheckDraft(typed = mapOf(Measure.Arm to "33")), emptyMap())
        val sent = server.sent()
        assertTrue("""{"armCm":33.0,"source":"manual"}""" in sent, sent)
    }

    @Test
    fun `an estimate sends only photos and maps its golden`() = runTest {
        server.answer(Goldens.file("progress_estimate"))
        assertEquals(
            PhotoEstimate(
                mapOf(Measure.Waist to 95.2, Measure.Hips to 104.0),
                Clarity.Medium,
                "Chest hidden by arms.",
            ),
            repository.estimate(photos).value(),
        )
        val sent = server.sent()
        assertTrue(sent.startsWith("POST /api/v1/progress/checks/estimate "), sent)
        assertFalse("""name="check"""" in sent, sent)
    }

    @Test
    fun `whoever would read the photos is named, or there is nobody`() = runTest {
        server.answer(Goldens.file("progress_assist"))
        assertEquals(PhotoReader("OpenAI", own = true), repository.reader().value())
        server.answer("""{"available":false,"ownProvider":false}""")
        assertEquals(null, repository.reader().value())
        server.answer("""{"available":true,"ownProvider":false}""")
        assertEquals(null, repository.reader().value())
    }

    @Test
    fun `comparing, deleting and reminding ask for what they say`() = runTest {
        server.answer(Goldens.file("progress_comparison"))
        assertEquals(Outcome.Ok(Unit), repository.compare())
        assertEquals("POST /api/v1/progress/compare", server.sent())

        server.answer(Goldens.file("progress_checks"))
        assertEquals(1, repository.delete("c1").value().checks.size)
        assertEquals("DELETE /api/v1/progress/checks/c1", server.sent())

        server.answer("""{"cadence":"biweekly","nextDueOn":"2026-10-22","due":true}""")
        assertEquals(
            CheckReminder(Cadence.Biweekly, LocalDate.of(2026, 10, 22), due = true),
            repository.remind(Cadence.Biweekly).value(),
        )
        assertEquals("""PUT /api/v1/progress/schedule {"cadence":"biweekly"}""", server.sent())

        server.answer("""{"due":false}""")
        assertEquals(CheckReminder(), repository.remind(null).value())
        assertEquals("""PUT /api/v1/progress/schedule {"cadence":""}""", server.sent())
    }

    @Test
    fun `a photo nobody can read says so in the server's words`() = runTest {
        server.answer("""{"error":{"message":"Photo estimates aren't available."}}""", 503)
        val refused = repository.estimate(photos) as Outcome.Err
        assertTrue("Photo estimates aren't available." in refused.error.toString(), refused.toString())
        server.answer("""{"error":{"message":"No."}}""", 422)
        assertTrue(repository.compare() is Outcome.Err)
        assertTrue(refused.error !is AppError.Network)
    }
}
