package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.common.SharedPictures
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.domain.repository.RecapRepository
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadRecap
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.PostRecap
import com.fernandocorreia.khepri.feature.reviews.ui.ReviewsModelTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private class FakeRecaps : RecapRepository {
    var unread: AppError? = null
    var posted: Outcome<RecapAudience> = Outcome.Ok(RecapAudience.Friends)
    var gate: CompletableDeferred<Unit>? = null
    val reads = mutableListOf<RecapRange>()
    val posts = mutableListOf<Pair<RecapRange, Boolean>>()

    override suspend fun recap(range: RecapRange): Outcome<Recap> {
        reads += range
        return unread?.let { Outcome.Err(it) }
            ?: Outcome.Ok(if (range == RecapRange.Week) previewRecap else previewMonth)
    }

    override suspend fun post(range: RecapRange, shareTraining: Boolean): Outcome<RecapAudience> {
        posts += range to shareTraining
        gate?.await()
        return posted
    }
}

class RecapViewModelTest : ReviewsModelTest() {
    private val repository = FakeRecaps()
    private val handle = SavedStateHandle()
    private var full = false
    private val pictures = SharedPictures { png -> if (full) null else "content://shares/${png.size}" }
    private val model by lazy { model() }

    private fun model() =
        RecapViewModel(
            LoadRecap(repository),
            PostRecap(repository, bus, writes),
            pictures,
            navigator,
            clock,
            handle,
        )

    private val state
        get() = model.state.value

    private fun send(event: RecapEvent) {
        model.onEvent(event)
        settle()
    }

    @Test
    fun `each range has its own recap, and the one picked comes back`() {
        watch(model.state)
        assertEquals(previewRecap, state.recap)
        send(RecapEvent.Pick(RecapRange.Month))
        assertEquals(previewMonth, state.recap)
        send(RecapEvent.Pick(RecapRange.Week))
        assertEquals(previewRecap, state.recap)
        send(RecapEvent.Pick(RecapRange.Month))
        assertEquals(RecapRange.Month, model().state.value.range)
    }

    @Test
    fun `a post friends see says so and reloads the feed`() {
        watch(model.state)
        send(RecapEvent.Post)
        assertEquals(RecapPost.Posted, state.post)
        assertFalse(state.isAsking)
        assertEquals(listOf(RecapRange.Week to false), repository.posts)
        assertEquals(listOf(DataScope.Social), bus.emitted)
    }

    @Test
    fun `a post nobody sees asks to share training, and posts again with it`() {
        watch(model.state)
        repository.posted = Outcome.Ok(RecapAudience.OnlyYou)
        send(RecapEvent.Post)
        assertEquals(RecapPost.Hidden, state.post)
        assertTrue(state.isAsking)
        send(RecapEvent.NotNow)
        assertFalse(state.isAsking)
        assertEquals(RecapPost.Hidden, state.post)
        repository.posted = Outcome.Ok(RecapAudience.Friends)
        send(RecapEvent.ShareTrainingAndPost)
        assertEquals(RecapPost.Posted, state.post)
        assertEquals(listOf(RecapRange.Week to false, RecapRange.Week to true), repository.posts)
    }

    @Test
    fun `a refused post says why, and only of its own range`() {
        watch(model.state)
        repository.posted = Outcome.Err(offline)
        send(RecapEvent.Post)
        assertEquals(RecapPost.Failed(offline), state.post)
        send(RecapEvent.Pick(RecapRange.Month))
        assertEquals(RecapPost.None, state.post)
        send(RecapEvent.Pick(RecapRange.Week))
        assertEquals(RecapPost.Failed(offline), state.post)
    }

    @Test
    fun `a post is made once, and is told of under its own range`() {
        watch(model.state)
        repository.gate = CompletableDeferred()
        repository.posted = Outcome.Ok(RecapAudience.OnlyYou)
        send(RecapEvent.Post)
        send(RecapEvent.Pick(RecapRange.Month))
        send(RecapEvent.Post)
        assertEquals(1, repository.posts.size)
        assertTrue(state.isPosting)
        repository.gate?.complete(Unit)
        settle()
        assertEquals(RecapPost.None, state.post)
        assertFalse(state.isPosting || state.isAsking)
        send(RecapEvent.Pick(RecapRange.Week))
        assertEquals(RecapPost.Hidden, state.post)
        assertTrue(state.isAsking)
    }

    @Test
    fun `it is shared with its picture, or in words when there is none`() = runBlocking {
        watch(model.state)
        send(RecapEvent.Share(ByteArray(3)))
        assertEquals(ShareRecap("content://shares/3"), model.effects.first())
        send(RecapEvent.Share(null))
        assertEquals(ShareRecap(null), model.effects.first())
        full = true
        send(RecapEvent.Share(ByteArray(3)))
        assertEquals(ShareRecap(null), model.effects.first())
    }

    @Test
    fun `one that did not load can be asked for again, and Done closes it`() {
        repository.unread = offline
        watch(model.state)
        assertEquals(Loadable.Failed(offline), state.page.content)
        repository.unread = null
        send(RecapEvent.Retry)
        assertEquals(previewRecap, state.recap)
        send(RecapEvent.Done)
        assertEquals(listOf<Route>(Sheet.Recap), navigator.closed)
    }
}
