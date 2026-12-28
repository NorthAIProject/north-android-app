package com.fernandocorreia.khepri.feature.nutrition.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.model.MealEstimate
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.model.PlanMacros
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.feature.nutrition.data.NutritionServer.Companion.golden
import com.fernandocorreia.khepri.feature.nutrition.data.repository.FoodLogRepositoryImpl
import com.fernandocorreia.khepri.feature.nutrition.data.repository.PlateScannerImpl
import com.fernandocorreia.khepri.feature.nutrition.domain.model.LoggedPlate
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateReader
import com.fernandocorreia.khepri.feature.nutrition.domain.model.PlateScan
import kotlinx.coroutines.runBlocking
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlateScannerTest {
    private val server = NutritionServer()
    private val kept = TestSnapshots()
    private val scanner by lazy {
        PlateScannerImpl(server.progress, server.plates, PickedFileBodies { _, type -> "jpeg".toRequestBody(type) })
    }
    private val photo = PickedFile("file:///1", "photo.jpg", "image/jpeg", 4)

    @After
    fun stop() {
        server.close()
        kept.close()
    }

    @Test
    fun `the contract's plate is read, from one part named photo`() = runBlocking {
        server.answer("POST nutrition/scans", golden("meal-scan"))
        val scan = (scanner.scan(photo) as Outcome.Ok).value as PlateScan.Plate
        assertEquals("Bitoque", scan.estimate.name)
        assertEquals(MealEstimate.Confidence.Medium, scan.estimate.confidence)
        assertEquals(PlanMacros(613.0, proteinG = 44.0, carbG = 44.0, fatG = 29.0), scan.estimate.totals)
        assertEquals(
            MealEstimate.Food("Bife", 150.0, PlanMacros(268.0, proteinG = 40.0, carbG = 0.0, fatG = 12.0)),
            scan.estimate.foods.first(),
        )
        val sent = server.sent("POST nutrition/scans").single()
        assertTrue(sent, "name=\"photo\"; filename=\"photo.jpg\"" in sent)
    }

    @Test
    fun `a photo without a plate says what it was`() = runBlocking {
        fun answer(kind: String) =
            server.answer("POST nutrition/scans", """{"kind":"$kind","providerLabel":"Claude","ownProvider":false}""")
        answer("menu")
        assertEquals(Outcome.Ok(PlateScan.Menu), scanner.scan(photo))
        answer("something new")
        assertEquals(Outcome.Ok(PlateScan.NoFood), scanner.scan(photo))
    }

    @Test
    fun `who reads photos is named only while somebody does`() = runBlocking {
        server.answer("GET progress/assist", """{"available":true,"providerLabel":"Claude","ownProvider":true}""")
        assertEquals(Outcome.Ok(PlateReader("Claude", own = true)), scanner.reader())
        server.answer("GET progress/assist", """{"available":false,"ownProvider":false}""")
        assertEquals(Outcome.Ok(null), scanner.reader())
    }

    @Test
    fun `a plate is logged with its id`() = runBlocking {
        server.answer("POST nutrition/log/estimates", golden("nutrition-log"), 201)
        val beer = MealEstimate.Food("Beer", 330.0, PlanMacros(140.0, 1.0, 10.0, 0.0), alcoholG = 13.0)
        val plate = LoggedPlate("1f0e3dad-9990-4b2b-8a4e-3f2f7c0f7a11", "Beer", listOf(beer))
        val log = FoodLogRepositoryImpl(server.nutrition, kept.snapshots(), kept.clock)
        assertEquals(Outcome.Ok(Unit), log.logPlate(plate))
        assertEquals(
            """{"id":"1f0e3dad-9990-4b2b-8a4e-3f2f7c0f7a11","name":"Beer","items":[{"name":"Beer","grams":330.0,""" +
                """"calories":140.0,"proteinG":1.0,"carbG":10.0,"fatG":0.0,"alcoholG":13.0}]}""",
            server.sent("POST nutrition/log/estimates").single(),
        )
    }
}
