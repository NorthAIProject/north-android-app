package com.fernandocorreia.khepri.feature.progress.ui.check

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CompareProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteCheckPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SetCheckReminder
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProgressCheckViewModelTest : CheckModelTest() {
    private val model by lazy {
        ProgressCheckViewModel(
            LoadProgressChecks(repository),
            LoadPhotoReader(repository),
            CheckActions(
                CompareProgressChecks(repository, writes, noGrace),
                DeleteProgressCheck(repository, bus, writes),
                SetCheckReminder(repository, writes),
                DeleteCheckPhotos(repository, bus, writes),
            ),
            kept,
            units,
            navigator,
            clock,
            bus,
        )
    }
    private val state
        get() = model.state.value

    private val shown
        get() = (state.page.content as Loadable.Content).value

    private fun send(event: ProgressCheckEvent) {
        model.onEvent(event)
        settle()
    }

    /** The person has opened the lock, as most of these tests want it. */
    private fun watchOpen() {
        lock.open()
        watch(model.state)
    }

    private fun see(id: String) = send(ProgressCheckEvent.Seen(shown.checks.first { it.id == id }))

    @Test
    fun `a check saved anywhere is read again, and New opens the form`() {
        repository.checks = previewChecks.copy(checks = emptyList())
        watch(model.state)
        assertEquals(emptyList<Any>(), shown.checks)
        repository.checks = previewChecks
        bus.changed(DataScope.Profile)
        settle()
        assertEquals(previewChecks, shown)
        send(ProgressCheckEvent.New)
        assertEquals(listOf(Sheet.NewProgressCheck), navigator.pushed)
    }

    @Test
    fun `a refresh that fails keeps the checks and who reads the photos`() {
        watch(model.state)
        repository.unread = offline
        repository.reader = Outcome.Err(offline)
        send(ProgressCheckEvent.Refresh)
        assertEquals(previewChecks, shown)
        assertNotNull(state.page.stale)
        assertEquals("Claude", state.reader?.provider)
        repository.reader = Outcome.Ok(null)
        send(ProgressCheckEvent.Refresh)
        assertNull(state.reader)
    }

    @Test
    fun `only the photos of a check on screen are read, once`() {
        watchOpen()
        assertEquals(emptyList<String>(), frames.asked)
        see("november")
        see("november")
        assertEquals(listOf("https://photos.test/front-2.jpg", "https://photos.test/side-2.jpg"), frames.asked)
        assertEquals(setOf("front-2", "side-2"), state.photos.keys)
    }

    @Test
    fun `a photo whose link ran out is read from the new one`() {
        frames.broken += "https://photos.test/front-2.jpg"
        watchOpen()
        see("november")
        assertEquals(setOf("side-2"), state.photos.keys)
        repository.checks = withLinks("https://photos.test/new/")
        send(ProgressCheckEvent.Refresh)
        assertEquals(setOf("side-2", "front-2"), state.photos.keys)
        assertEquals("https://photos.test/new/front-2.jpg", frames.asked.last())
        assertEquals(3, frames.asked.size)
    }

    @Test
    fun `a link that ran out on a screen left open is replaced without being asked`() {
        watchOpen()
        frames.broken += listOf("https://photos.test/front-2.jpg", "https://photos.test/side-2.jpg")
        repository.checks = withLinks("https://photos.test/new/")
        val before = repository.reads
        see("november")
        assertEquals(setOf("front-2", "side-2"), state.photos.keys)
        // Both photos share one answer.
        assertEquals(before + 1, repository.reads)
    }

    @Test
    fun `every check the server gives is asked for`() {
        watch(model.state)
        assertEquals(listOf<Int?>(52), repository.askedFor.distinct())
    }

    @Test
    fun `a deletion, which answers with the last checks alone, leaves the older ones on the page`() {
        watchOpen()
        see("october")
        repository.answersWith = 1
        // What is read again after it never comes, so the page is what the deletion left.
        repository.readGate = CompletableDeferred()
        send(ProgressCheckEvent.Delete("november"))
        assertEquals(listOf("october", "september"), shown.checks.map { it.id })
        send(ProgressCheckEvent.Wipe)
        assertEquals(listOf("october", "september"), shown.checks.map { it.id })
        assertTrue(shown.checks.all { it.photos.isEmpty() })
    }

    private fun withLinks(start: String) =
        previewChecks.copy(
            checks =
                previewChecks.checks.map { check ->
                    check.copy(photos = check.photos.mapValues { (_, it) -> it.copy(url = "$start${it.mediaId}.jpg") })
                }
        )

    @Test
    fun `deleting asks first, and takes the check and its photos away`() {
        watchOpen()
        see("november")
        send(ProgressCheckEvent.Show(CheckOverlay.Delete("november")))
        assertEquals(emptyList<Any?>(), repository.sent)
        repository.gate = CompletableDeferred()
        send(ProgressCheckEvent.Delete("november"))
        send(ProgressCheckEvent.Delete("november"))
        assertNull(state.overlay)
        assertEquals(setOf<CheckPart>(CheckPart.Check("november")), state.pending)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(listOf<Any?>("delete november"), repository.sent)
        assertEquals(listOf("october", "september"), shown.checks.map { it.id })
        assertEquals(emptySet<String>(), state.photos.keys)
        assertEquals(emptySet<CheckPart>(), state.pending)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `a read that began before a deletion does not bring the check back`() {
        watch(model.state)
        val slow = CompletableDeferred<Unit>()
        repository.readGate = slow
        send(ProgressCheckEvent.Refresh)
        // The read the deletion asks for never answers, so it cannot put the page right.
        repository.readGate = CompletableDeferred()
        send(ProgressCheckEvent.Delete("november"))
        slow.complete(Unit)
        settle()
        assertEquals(listOf("october", "september"), shown.checks.map { it.id })
    }

    @Test
    fun `a refused deletion keeps the check and says why under it`() {
        watch(model.state)
        repository.refusal = offline
        send(ProgressCheckEvent.Delete("october"))
        assertEquals(previewChecks, shown)
        assertEquals(CheckRefusal(CheckPart.Check("october"), offline), state.refusal)
        repository.refusal = null
        send(ProgressCheckEvent.Delete("october"))
        assertNull(state.refusal)
    }

    @Test
    fun `the reminder is saved as it is picked, unless it is the one there is`() {
        watch(model.state)
        send(ProgressCheckEvent.Show(CheckOverlay.Reminder))
        send(ProgressCheckEvent.Remind(Cadence.Monthly))
        assertNull(state.overlay)
        assertEquals(emptyList<Any?>(), repository.sent)
        send(ProgressCheckEvent.Remind(null))
        assertEquals(listOf<Any?>(null), repository.sent)
        assertNull(shown.reminder.cadence)
        repository.refusal = offline
        send(ProgressCheckEvent.Remind(Cadence.Weekly))
        assertNull(shown.reminder.cadence)
        assertEquals(CheckRefusal(CheckPart.Reminder, offline), state.refusal)
        assertEquals(emptyList<DataScope>(), bus.emitted)
    }

    @Test
    fun `a comparison waits until what was made is on screen`() {
        watch(model.state)
        val slow = CompletableDeferred<Unit>()
        repository.readGate = slow
        send(ProgressCheckEvent.Compare)
        send(ProgressCheckEvent.Compare)
        assertEquals(setOf<CheckPart>(CheckPart.Comparison), state.pending)
        slow.complete(Unit)
        settle()
        assertEquals(listOf<Any?>("compare"), repository.sent)
        assertEquals("Compared again.", shown.comparison?.summary)
        assertEquals(emptySet<CheckPart>(), state.pending)
    }

    @Test
    fun `a comparison refused says the server's reason, and one dropped by signing out nothing`() {
        watch(model.state)
        repository.refusal = busy
        send(ProgressCheckEvent.Compare)
        assertEquals(CheckRefusal(CheckPart.Comparison, busy), state.refusal)
        assertEquals(previewChecks, shown)
        assertEquals(emptySet<CheckPart>(), state.pending)
        repository.refusal = AppError.SignedOut
        send(ProgressCheckEvent.Compare)
        assertNull(state.refusal)
    }

    @Test
    fun `locked, no photo is read at all, and the ones asked for come when it opens`() {
        watch(model.state)
        see("november")
        assertEquals(PhotoGate(isOn = true, isOpen = false), state.gate)
        assertEquals(emptyList<String>(), frames.asked)
        send(ProgressCheckEvent.Unlocked(done = false))
        assertTrue(state.gate.hasFailed)
        assertEquals(emptyList<String>(), frames.asked)
        send(ProgressCheckEvent.Unlocked(done = true))
        assertEquals(PhotoGate(isOn = true, isOpen = true), state.gate)
        assertEquals(setOf("front-2", "side-2"), state.photos.keys)
        // The app left the screen.
        lock.close()
        settle()
        assertEquals(emptySet<String>(), state.photos.keys)
        see("october")
        assertEquals(2, frames.asked.size)
    }

    @Test
    fun `switched off, photos show without asking, and switched on again they are gone`() {
        watch(model.state)
        see("november")
        send(ProgressCheckEvent.SwitchLock(on = false))
        assertEquals(PhotoGate(isOn = false, isOpen = true), state.gate)
        assertEquals(setOf("front-2", "side-2"), state.photos.keys)
        send(ProgressCheckEvent.SwitchLock(on = true))
        assertEquals(PhotoGate(isOn = true, isOpen = false), state.gate)
        assertEquals(emptySet<String>(), state.photos.keys)
    }

    @Test
    fun `every photo can be deleted at once, and the numbers stay`() {
        watchOpen()
        see("november")
        send(ProgressCheckEvent.Show(CheckOverlay.Wipe))
        assertEquals(emptyList<Any?>(), repository.sent)
        send(ProgressCheckEvent.Wipe)
        assertNull(state.overlay)
        assertEquals(listOf<Any?>("delete photos"), repository.sent)
        assertEquals(previewChecks.checks.map { it.values }, shown.checks.map { it.values })
        assertEquals(emptySet<String>(), state.photos.keys)
        assertEquals(listOf(DataScope.Profile), bus.emitted)
    }

    @Test
    fun `a check opens on its result, and the trends on theirs`() {
        watch(model.state)
        send(ProgressCheckEvent.Open("october"))
        send(ProgressCheckEvent.Trends)
        assertEquals(listOf(Route.ProgressCheckResult("october"), Route.ProgressTrends), navigator.pushed)
    }
}
