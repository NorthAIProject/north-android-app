package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.ProgressApi
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.data.remote.ProgressUploadApi
import com.fernandocorreia.khepri.feature.progress.data.repository.ProgressCheckRepositoryImpl
import com.fernandocorreia.khepri.feature.progress.domain.model.BmiBand
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyFat
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckComparison
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.FatConfidence
import com.fernandocorreia.khepri.feature.progress.domain.model.FatSource
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReading
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoRefusal
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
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
        )
    private val photos =
        mapOf(
            Pose.Side to PhotoCopy("side bytes".encodeToByteArray()),
            Pose.Front to PhotoCopy("front bytes".encodeToByteArray()),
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
                            Measure.Neck to 40.0,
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
                    profile = EquationProfile.Male,
                    pose = PoseState.Relaxed,
                    composition =
                        BodyComposition(
                            bmi = 29.2,
                            bmiBand = BmiBand.Overweight,
                            waistToHeight = 0.52,
                            tapePct = 21.7,
                            bodyFat =
                                BodyFat(Span(18.0, 22.0), FatSource.Hybrid, FatConfidence.ModerateHigh, agrees = true),
                            leanKg = Span(78.0, 82.0),
                            ffmi = Span(22.5, 23.7),
                            targetPct = Span(8.0, 28.0),
                        ),
                    reading =
                        PhotoReading(
                            id = "55555555-5555-5555-5555-555555555555",
                            range = Span(18.0, 21.0),
                            cues = listOf("Waist outline visible from the front."),
                            doubts = listOf("No back photo."),
                            provider = "Anthropic (Claude)",
                        ),
                    basis = "hybrid claude-haiku-5-5",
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
    fun `words this build does not know are left out, and still break a trend`() = runTest {
        val word = JsonPrimitive("something_new")
        server.answer(
            Goldens.file("progress_checks") { list ->
                list.editFirst("checks") { check ->
                    check
                        .with("equationProfile", word)
                        .with("poseState", word)
                        .edit("photoEstimate") { it.with("lighting", word).with("quality", word) }
                        .edit("composition") { composition ->
                            composition.with("bmiBand", word).with("unavailable", word).edit("bodyFat") {
                                it.with("source", word).with("confidence", word).with("agreement", word)
                            }
                        }
                }
            }
        )
        val check = repository.checks().value().checks.single()
        assertEquals(null, check.profile)
        assertEquals(null, check.pose)
        assertEquals(null, check.reading?.lighting)
        assertEquals(null, check.composition?.bmiBand)
        assertEquals(null, check.composition?.ageGate)
        assertEquals(BodyFat(Span(18.0, 22.0)), check.composition?.bodyFat)
        assertEquals("something_new claude-haiku-5-5", check.basis)
    }

    @Test
    fun `a check from before the body fat range has none, and no basis`() = runTest {
        server.answer(
            Goldens.file("progress_checks") { list ->
                list.editFirst("checks") { JsonObject(it - listOf("composition", "photoEstimate", "poseState")) }
            }
        )
        val check = repository.checks(52).value().checks.single()
        assertEquals("GET /api/v1/progress/checks", server.sent())
        assertEquals(listOf(null, null, null), listOf(check.composition, check.reading, check.basis))
    }

    @Test
    fun `as many checks are asked for as are wanted`() = runTest {
        server.answer(Goldens.file("progress_checks"))
        repository.checks(52)
        assertEquals("/api/v1/progress/checks?limit=52", server.asked())
    }

    @Test
    fun `a check goes up with its numbers as a field, not a file, and a photo per pose`() = runTest {
        server.answer(created, 201)
        val check =
            NewCheck(
                measuredOn = LocalDate.of(2026, 10, 12),
                values = mapOf(Measure.Weight to 80.0, Measure.Waist to 85.5, Measure.NarrowWaist to 80.0),
                profile = EquationProfile.Female,
                pose = PoseState.Flexed,
                readingId = "r1",
            )
        assertEquals(Outcome.Ok("88888888-8888-8888-8888-888888888888"), repository.save(check, photos))
        val sent = server.sent()
        assertTrue(sent.startsWith("POST /api/v1/progress/checks "), sent)
        assertTrue("""form-data; name="check"""" + "\r\n" in sent, sent)
        assertTrue(
            """{"measuredOn":"2026-10-12","weightKg":80.0,"waistCm":85.5,"waistNarrowCm":80.0,""" +
                """"equationProfile":"female","poseState":"flexed","estimatedFields":[],"photoEstimateId":"r1"}""" in
                sent,
            sent,
        )
        assertTrue("""name="front"; filename="front.jpg"""" in sent, sent)
        assertTrue("""name="side"; filename="side.jpg"""" in sent, sent)
        assertTrue(sent.indexOf("front bytes") in 0..sent.indexOf("side bytes"), sent)
        assertFalse("""name="back"""" in sent, sent)
    }

    @Test
    fun `a date nobody picked is left to the server, and a check without photos has no pose`() = runTest {
        server.answer(created, 201)
        repository.save(NewCheck(null, mapOf(Measure.Arm to 33.0, Measure.Height to 180.0), null), emptyMap())
        val sent = server.sent()
        assertTrue("""{"armCm":33.0,"heightCm":180.0,"estimatedFields":[]}""" in sent, sent)
    }

    @Test
    fun `a reading gets the photos and no tape, its setup as a field and not a file`() = runTest {
        server.answer(Goldens.file("body_fat"))
        val setup = ReadingSetup(182.0, 97.0, EquationProfile.Male, PoseState.Relaxed)
        assertEquals(
            ReadingAnswer.Read("55555555-5555-5555-5555-555555555555"),
            repository.read(setup, photos).value(),
        )
        val sent = server.sent()
        assertTrue(sent.startsWith("POST /api/v1/progress/checks/body-fat "), sent)
        assertTrue("""form-data; name="setup"""" + "\r\n" in sent, sent)
        assertTrue(
            """{"heightCm":182.0,"weightKg":97.0,"equationProfile":"male","poseState":"relaxed"}""" in sent,
            sent,
        )
        assertTrue("""name="front"; filename="front.jpg"""" in sent, sent)
    }

    @Test
    fun `refused photos say why, and a reason this build does not know is some other one`() = runTest {
        server.answer(Goldens.file("body_fat_rejected"))
        val setup = ReadingSetup(null, null, null, PoseState.Relaxed)
        assertEquals(
            ReadingAnswer.Refused(setOf(PhotoRefusal.LooseClothing), listOf("Wear fitted clothing.")),
            repository.read(setup, photos).value(),
        )
        server.answer(
            Goldens.file("body_fat_rejected") {
                it.with("status", JsonPrimitive("held"))
                    .with("rejectionReasons", JsonArray(listOf("non_adult_or_uncertain", "fog").map(::JsonPrimitive)))
            }
        )
        assertEquals(
            setOf(PhotoRefusal.NonAdultOrUncertain, PhotoRefusal.Other),
            (repository.read(setup, photos).value() as ReadingAnswer.Refused).reasons,
        )
    }

    @Test
    fun `whoever would read the photos is named, or there is nobody`() = runTest {
        server.answer(Goldens.file("progress_assist"))
        assertEquals(PhotoReader("OpenAI", own = true, readsBodyFat = true), repository.reader().value())
        server.answer(
            """{"available":true,"ownProvider":false,"providerLabel":"Anthropic (Claude)","bodyFatUnavailable":"off"}"""
        )
        assertEquals(PhotoReader("Anthropic (Claude)", own = false), repository.reader().value())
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

        server.answer(Goldens.file("progress_checks"))
        assertEquals(1, repository.deletePhotos().value().checks.size)
        assertEquals("DELETE /api/v1/progress/photos", server.sent())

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
        val setup = ReadingSetup(null, null, null, PoseState.Relaxed)
        val refused = repository.read(setup, photos) as Outcome.Err
        assertTrue("Photo estimates aren't available." in refused.error.toString(), refused.toString())
        server.answer("""{"error":{"message":"No."}}""", 422)
        assertTrue(repository.compare() is Outcome.Err)
        assertTrue(refused.error !is AppError.Network)
    }
}
