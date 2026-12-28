package com.fernandocorreia.khepri.feature.friends.ui.awards

import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.friends.domain.usecase.LoadOwnAwards
import com.fernandocorreia.khepri.feature.friends.ui.FakeAwards
import com.fernandocorreia.khepri.feature.friends.ui.FriendsModelTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class AwardsCardViewModelTest : FriendsModelTest() {
    private val awards = FakeAwards()
    private val card by lazy {
        AwardsCardViewModel(LoadOwnAwards(awards), navigator, clock, bus).also { watch(it.state) }
    }

    @Test
    fun `it reads only your awards, and again after any write`() {
        assertEquals(previewAwards, card.state.value)
        assertEquals(listOf("awards"), awards.asked)
        awards.mine = previewAwards.copy(earned = emptyList())
        bus.changed(DataScope.Training)
        settle()
        assertEquals(emptyList<Any>(), card.state.value?.earned)
    }

    @Test
    fun `it is read again when Progress comes back after a while, so last month's challenge does not linger`() {
        val model = AwardsCardViewModel(LoadOwnAwards(awards), navigator, clock, bus)
        cover(watch(model.state))
        awards.mine = previewAwards.copy(challenge = null)
        watch(model.state)
        assertNull(model.state.value?.challenge)
    }

    @Test
    fun `a reload that fails keeps the card, and one that never loaded has nothing to count`() {
        awards.refusal = offline
        assertNull(card.state.value)
        awards.refusal = null
        bus.changed(DataScope.Training)
        settle()
        awards.refusal = offline
        bus.changed(DataScope.Training)
        settle()
        assertEquals(previewAwards, card.state.value)
    }

    @Test
    fun `it opens your own profile, or the awards screen without a handle`() {
        card.open()
        awards.mine = previewAwards.copy(handle = null)
        bus.changed(DataScope.Training)
        settle()
        card.open()
        assertEquals(listOf(Route.Profile("sam_lifts"), Route.Section("awards")), navigator.pushed)
    }
}
