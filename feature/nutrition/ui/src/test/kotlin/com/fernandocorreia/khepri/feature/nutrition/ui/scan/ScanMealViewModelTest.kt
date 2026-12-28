package com.fernandocorreia.khepri.feature.nutrition.ui.scan

import androidx.lifecycle.SavedStateHandle
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateScan
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LoadPlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.LogPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.ScanPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.usecase.TakePlatePhoto
import com.fernandocorreia.khepri.feature.nutrition.ui.FakeFoodLog
import com.fernandocorreia.khepri.feature.nutrition.ui.FakePhotos
import com.fernandocorreia.khepri.feature.nutrition.ui.FakePlateScanner
import com.fernandocorreia.khepri.feature.nutrition.ui.ModelTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScanMealViewModelTest : ModelTest() {
    private val food = FakeFoodLog()
    private val scanner = FakePlateScanner()
    private val photos = FakePhotos()
    private val saved = SavedStateHandle()

    private fun model() =
        ScanMealViewModel(
                ScanMealActions(
                    LoadPlateReader(scanner),
                    TakePlatePhoto(photos),
                    ScanPlate(photos, photos, scanner),
                    LogPlate(food, writes),
                    CoroutineScope(main.dispatcher),
                ),
                navigator,
                saved,
            )
            .also { advance() }

    private fun ScanMealViewModel.send(event: ScanMealEvent) {
        onEvent(event)
        advance()
    }

    @Test
    fun `a plate is corrected, then added as it stands`() {
        val model = model()
        model.send(ScanMealEvent.PhotoPicked("library-1"))
        assertEquals(587.5, model.state.value.draft?.totals?.calories)
        model.send(ScanMealEvent.Weigh(0, ""))
        assertFalse(model.state.value.canAdd, "a weight is missing")
        model.send(ScanMealEvent.Weigh(0, "70"))
        model.send(ScanMealEvent.Remove(2))
        assertEquals(372.0, model.state.value.draft?.totals?.calories)
        model.send(ScanMealEvent.Add)
        assertEquals(listOf(70.0, 180.0), food.plates.single().foods.map { it.grams })
        assertEquals(listOf(DataScope.Nutrition, DataScope.Day), bus.emitted)
        assertEquals(listOf<Route>(Sheet.ScanMeal), navigator.closed)
        assertEquals(emptySet<String>(), photos.prepared)
    }

    @Test
    fun `an add that fails keeps the plate, and its retry has the same id`() {
        val model = model()
        model.send(ScanMealEvent.PhotoPicked("library-1"))
        food.write = Outcome.Err(offline)
        repeat(2) { model.send(ScanMealEvent.Add) }
        assertEquals(offline, model.state.value.error)
        assertEquals(1, food.plates.map { it.id }.distinct().size)
        assertEquals(emptyList<Route>(), navigator.closed)
        model.send(ScanMealEvent.PhotoPicked("library-2"))
        assertNotEquals(food.plates.first().id, model.state.value.draft?.id)
    }

    @Test
    fun `a photo without a plate says why and keeps the last one`() {
        val model = model()
        model.send(ScanMealEvent.PhotoPicked("library-1"))
        val plate = model.state.value.draft
        scanner.scan = Outcome.Ok(PlateScan.Menu)
        model.send(ScanMealEvent.PhotoPicked("library-2"))
        assertEquals(ScanProblem.Menu, model.state.value.problem)
        assertEquals(plate, model.state.value.draft)
        scanner.scan = Outcome.Ok(PlateScan.NoFood)
        model.send(ScanMealEvent.PhotoPicked("library-3"))
        assertEquals(ScanProblem.NoFood, model.state.value.problem)
        photos.isReadable = false
        model.send(ScanMealEvent.PhotoPicked("library-4"))
        assertEquals(ScanProblem.Unreadable, model.state.value.problem)
        assertEquals(3, scanner.scanned.size)
    }

    @Test
    fun `a photo taken while the process died is read, and no capture is left`() {
        val model = model()
        model.send(ScanMealEvent.TakePhoto)
        assertEquals(ScanMealEffect.OpenCamera("capture-1"), runBlocking { model.effects.first() })
        assertEquals(setOf("capture-1"), photos.captures)
        val again = model()
        again.send(ScanMealEvent.CameraClosed(taken = true))
        assertEquals("Salmon bowl", again.state.value.draft?.name)
        assertEquals(emptySet<String>(), photos.captures)
        again.send(ScanMealEvent.TakePhoto)
        again.send(ScanMealEvent.CameraClosed(taken = false))
        again.send(ScanMealEvent.TakePhoto)
        again.send(ScanMealEvent.CameraMissing)
        assertEquals(ScanProblem.NoCamera, again.state.value.problem)
        assertEquals(emptySet<String>(), photos.captures)
    }

    @Test
    fun `nobody to read photos is said, and a failed question can be asked again`() {
        scanner.reader = Outcome.Err(offline)
        val model = model()
        assertEquals(offline, model.state.value.error)
        assertFalse(model.state.value.isUnavailable)
        scanner.reader = Outcome.Ok(null)
        model.send(ScanMealEvent.Retry)
        assertNull(model.state.value.error)
        assertTrue(model.state.value.isUnavailable)
    }
}
