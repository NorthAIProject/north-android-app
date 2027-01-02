package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationRegistry
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.QueuedNavigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.screenshot.ScreenshotHarness
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.immediateAccountWrites
import com.fernandocorreia.khepri.feature.progress.domain.lock.PhotoLock
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import com.fernandocorreia.khepri.feature.progress.domain.repository.BodyScanRepository
import com.fernandocorreia.khepri.feature.progress.domain.usecase.AddBodyScan
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CompareProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteBodyScan
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteCheckPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadBodyScans
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadCheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.ReadBodyFat
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SetCheckReminder
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.FakeAccountUnits
import com.fernandocorreia.khepri.feature.progress.ui.check.form.FaceHiding
import com.fernandocorreia.khepri.feature.progress.ui.check.form.FakeCaptures
import com.fernandocorreia.khepri.feature.progress.ui.check.form.FakeCopies
import com.fernandocorreia.khepri.feature.progress.ui.check.form.FakeFaces
import com.fernandocorreia.khepri.feature.progress.ui.check.form.FakeFormFiles
import com.fernandocorreia.khepri.feature.progress.ui.check.form.NewCheckPhotos
import com.fernandocorreia.khepri.feature.progress.ui.check.form.NewCheckSources
import com.fernandocorreia.khepri.feature.progress.ui.check.form.NewCheckViewModel
import com.fernandocorreia.khepri.feature.progress.ui.check.form.SendCheck
import com.fernandocorreia.khepri.feature.progress.ui.check.result.CheckResultViewModel
import com.fernandocorreia.khepri.feature.progress.ui.check.trends.TrendsActions
import com.fernandocorreia.khepri.feature.progress.ui.check.trends.TrendsViewModel
import com.fernandocorreia.khepri.feature.progress.ui.navigation.CheckPages
import com.fernandocorreia.khepri.feature.progress.ui.navigation.InsightsPages
import com.fernandocorreia.khepri.feature.progress.ui.navigation.ProgressEntries
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1000dp-xhdpi")
class CheckNavigationTest {
    @get:Rule val compose = createComposeRule()

    private val repository = FakeProgressChecks()
    private val bus = FakeDataChangeBus()
    private val writes = immediateAccountWrites()
    private val askedFor = mutableListOf<String>()

    /** The page draws what it is given; an empty frame will do. */
    private val frames =
        object : PhotoFrames {
            override suspend fun frame(address: String, size: FrameSize): ImageBitmap? {
                askedFor += address
                return null
            }

            override suspend fun frame(copy: PhotoCopy) = null
        }
    private val copies = FakeCopies()
    private val files = CheckPhotoFiles(FakeFormFiles(), FakeCaptures(), CoroutineScope(Dispatchers.Unconfined))
    private val navigator =
        QueuedNavigator(
            object : PendingLinks {
                override suspend fun put(destination: AppDestination) = Unit

                override suspend fun waiting(): List<AppDestination> = emptyList()

                override suspend fun remove(destination: AppDestination) = Unit
            },
            CoroutineScope(Dispatchers.Unconfined),
        )
    private val host =
        NavigationState(
            SavedStateHandle(),
            navigator,
            object : SignedInState {
                override val account = MutableStateFlow<String?>("u1")
            },
            NavigationRegistry(),
        )
    private val kept = KeptPhotos(frames, PhotoLock(FakeLockStore()), LoadProgressChecks(repository))
    private val units = FakeAccountUnits(imperial = false)
    private val sharing =
        object : AiSharing {
            override val declined = MutableStateFlow(false)
        }
    private val load = LoadProgressChecks(repository)
    private val reader = LoadPhotoReader(repository)
    private val list by lazy {
        ProgressCheckViewModel(
            load,
            reader,
            CheckActions(
                CompareProgressChecks(repository, writes, noGrace),
                DeleteProgressCheck(repository, bus, writes),
                SetCheckReminder(repository, writes),
                DeleteCheckPhotos(repository, bus, writes),
            ),
            kept,
            units,
            navigator,
            CLOCK,
            bus,
        )
    }
    private val form by lazy {
        NewCheckViewModel(
            NewCheckSources(load, LoadCheckPerson { Outcome.Ok(CheckPerson()) }, reader, units, sharing),
            NewCheckPhotos(files, FaceHiding(FakeFaces(), copies, frames), kept),
            SendCheck(
                ReadBodyFat(repository, copies, noGrace),
                SaveProgressCheck(repository, copies, bus, writes, noGrace, files),
            ),
            navigator,
            CLOCK,
            SavedStateHandle(),
        )
    }

    private fun result(route: Route.ProgressCheckResult) =
        CheckResultViewModel(
            route,
            load,
            DeleteProgressCheck(repository, bus, writes),
            kept,
            units,
            navigator,
            CLOCK,
            bus,
        )

    private val trends by lazy {
        val scans = NoScans()
        val actions =
            TrendsActions(load, LoadBodyScans(scans), AddBodyScan(scans, writes), DeleteBodyScan(scans, writes))
        TrendsViewModel(actions, units, navigator, CLOCK, bus, SavedStateHandle())
    }

    private fun show() {
        val entries =
            ProgressEntries(
                insights = { error("not here") },
                stats = { error("not here") },
                lift = { error("not here") },
                pages = InsightsPages(),
                checks = CheckPages({ list }, { form }, { route -> remember(route) { result(route) } }, { trends }),
            )
        ScreenshotHarness(compose).show { TabHost(host, setOf(entries)) }
        compose.runOnIdle { navigator.open(AppDestination.Section("progress-check")) }
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private val top: Route
        get() = compose.runOnIdle { host.stack(AppTab.More).last() }

    @Test
    fun `a number typed into the form is saved, and the sheet closes over its result`() {
        repository.checks = repository.checks.copy(checks = listOf(repository.checks.checks.first().copy(id = "new")))
        show()
        compose.onNodeWithTag("progress-check").assertIsDisplayed()
        tap("progress-new")
        assertEquals(Sheet.NewProgressCheck, top)
        compose.onNodeWithTag("progress-waist").performScrollTo().performTextInput("84.5")
        compose.onNodeWithTag("progress-next").performScrollTo()
        tap("progress-next")
        compose.onNodeWithTag("progress-save").performScrollTo()
        tap("progress-save")
        val saved = NewCheck(null, mapOf(Measure.Waist to 84.5), EquationProfile.Male)
        assertEquals(listOf<Any?>(SentCheck(saved)), repository.sent)
        assertEquals(Route.ProgressCheckResult("new"), top)
        compose.onNodeWithTag("progress-result").assertIsDisplayed()
    }

    @Test
    fun `a check opens from its row, and the trends from the top`() {
        show()
        tap("progress-trends")
        assertEquals(Route.ProgressTrends, top)
        compose.runOnIdle { navigator.close(Route.ProgressTrends) }
        compose.onNodeWithTag("progress-check-scroll").performScrollToNode(hasTestTag("progress-check-october"))
        tap("progress-check-october")
        assertEquals(Route.ProgressCheckResult("october"), top)
    }

    /** The phone of these tests has no PIN, pattern or password, so there is nothing to ask the person for. */
    @Test
    fun `a phone without a screen lock opens its kept photos with one tap`() {
        show()
        compose.onNodeWithTag("progress-check-scroll").performScrollToNode(hasTestTag("progress-unlock"))
        assertEquals(emptyList<String>(), askedFor)
        tap("progress-unlock")
        compose.onNodeWithTag("progress-unlock").assertDoesNotExist()
        assertTrue(askedFor.isNotEmpty())
    }

    @Test
    fun `a check is deleted once the question is answered`() {
        show()
        compose.onNodeWithTag("progress-check-scroll").performScrollToNode(hasTestTag("progress-check-october"))
        tap("progress-check-october-options")
        tap("progress-delete")
        tap("progress-delete-cancel")
        assertEquals(emptyList<Any?>(), repository.sent)
        tap("progress-check-october-options")
        tap("progress-delete")
        tap("progress-delete-confirm")
        assertEquals(listOf<Any?>("delete october"), repository.sent)
        compose.onNodeWithTag("progress-check-october").assertDoesNotExist()
    }
}

private class NoScans : BodyScanRepository {
    override suspend fun scans() = Outcome.Ok(emptyList<BodyScan>())

    override suspend fun add(scannedOn: LocalDate?, method: ScanMethod, bodyFatPct: Double) = scans()

    override suspend fun delete(id: String) = scans()
}
