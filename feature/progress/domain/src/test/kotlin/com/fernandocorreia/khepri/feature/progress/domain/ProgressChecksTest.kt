package com.fernandocorreia.khepri.feature.progress.domain

import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.Reading
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** iOS `ProgressCheckDraftTests` and `ProgressCheckHistoryTests`. */
class ProgressChecksTest {
    private val october: LocalDate = LocalDate.of(2026, 10, 1)

    @Test
    fun `either decimal mark reads, blank is not measured and words hold the save`() {
        val draft =
            CheckDraft(
                typed =
                    mapOf(
                        Measure.Waist to "82,5",
                        Measure.Hips to " 98.4 ",
                        Measure.Chest to "",
                        Measure.Thigh to "55,",
                        Measure.Arm to "abc",
                    )
            )
        assertEquals(82.5, draft.number(Measure.Waist))
        assertEquals(98.4, draft.number(Measure.Hips))
        assertNull(draft.number(Measure.Chest))
        assertEquals(55.0, draft.number(Measure.Thigh))
        assertEquals(setOf(Measure.Arm), draft.invalid)
        assertTrue(draft.hasNumber)
        assertFalse(CheckDraft().hasNumber)
    }

    @Test
    fun `what Kotlin would read as a number and a person would not is not one`() {
        for (text in listOf("80d", "8e1", "1.2.3", "NaN", ".", "-")) {
            val draft = CheckDraft().with(Measure.Weight, text)
            assertNull(draft.number(Measure.Weight), text)
            assertEquals(setOf(Measure.Weight), draft.invalid, text)
        }
    }

    @Test
    fun `an estimate fills the empty fields, keeps the typed ones and marks the check`() {
        val typed = CheckDraft(typed = mapOf(Measure.Hips to "100", Measure.Waist to " "))
        val estimate = PhotoEstimate(mapOf(Measure.Waist to 84.4, Measure.Hips to 97.0), Clarity.Medium, "Loose shirt.")
        val applied = typed.apply(estimate, decimalMark = ',')
        assertEquals(1, applied.filled)
        assertEquals(1, applied.kept)
        assertEquals("84,4", applied.draft.typed[Measure.Waist])
        assertEquals("100", applied.draft.typed[Measure.Hips])
        assertNull(applied.draft.number(Measure.Chest))
        assertEquals(CheckDraft.Assist(Clarity.Medium, "Loose shirt."), applied.draft.assist)
    }

    @Test
    fun `an estimate is written to one decimal, and a whole one without any`() {
        val estimate =
            PhotoEstimate(mapOf(Measure.Waist to 95.26, Measure.Hips to 100.0, Measure.Chest to 0.0), Clarity.Low, "")
        val applied = CheckDraft().apply(estimate, decimalMark = '.')
        assertEquals(mapOf(Measure.Waist to "95.3", Measure.Hips to "100"), applied.draft.typed)
        assertEquals(2, applied.filled)
    }

    @Test
    fun `an estimate that filled nothing leaves the check as typed`() {
        val draft = CheckDraft()
        val applied = draft.apply(PhotoEstimate(emptyMap(), Clarity.Low, "Too dark."), decimalMark = '.')
        assertEquals(0, applied.filled + applied.kept)
        assertSame(draft, applied.draft)
    }

    @Test
    fun `numbers compare with the check before, and a carried weight neither shows a change nor is a base for one`() {
        val older =
            check("a", 0, mapOf(Measure.Weight to 81.0, Measure.Waist to 86.0, Measure.Hips to 99.0), carried = true)
        val newer = check("b", 7, mapOf(Measure.Weight to 80.2, Measure.Waist to 84.9, Measure.Hips to 99.0))
        val carried = check("c", 14, mapOf(Measure.Weight to 80.2), carried = true)
        val list = ProgressChecks(listOf(carried, newer, older), CheckReminder())
        assertEquals(
            listOf(
                listOf(Reading(Measure.Weight, 80.2, change = null, carried = true)),
                listOf(
                    Reading(Measure.Weight, 80.2, change = null, carried = false),
                    Reading(Measure.Waist, 84.9, change = -1.1, carried = false),
                    Reading(Measure.Hips, 99.0, change = null, carried = false),
                ),
                listOf(
                    Reading(Measure.Weight, 81.0, change = null, carried = true),
                    Reading(Measure.Waist, 86.0, change = null, carried = false),
                    Reading(Measure.Hips, 99.0, change = null, carried = false),
                ),
            ),
            list.history.map { it.second },
        )
    }

    @Test
    fun `each pose's last photo is the newest any check has`() {
        val new = check("new", 7, photos = mapOf(Pose.Front to photo("new-front")))
        val old = check("old", 0, photos = mapOf(Pose.Front to photo("old-front"), Pose.Side to photo("old-side")))
        assertEquals(
            mapOf(Pose.Front to photo("new-front"), Pose.Side to photo("old-side")),
            ProgressChecks(listOf(new, old), CheckReminder()).lastPhotos,
        )
    }

    private fun photo(id: String) = CheckPhoto("https://storage.test/$id", id)

    private fun check(
        id: String,
        daysOn: Long,
        values: Map<Measure, Double> = emptyMap(),
        carried: Boolean = false,
        photos: Map<Pose, CheckPhoto> = emptyMap(),
    ) = ProgressCheck(id, october.plusDays(daysOn), values, carried, photos = photos)
}
