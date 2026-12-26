package com.fernandocorreia.khepri.feature.progress.ui.check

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
import com.fernandocorreia.khepri.core.common.SignedInState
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
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CompareProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.DeleteProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.EstimateFromPhotos
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SaveProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.usecase.SetCheckReminder
import com.fernandocorreia.khepri.feature.progress.ui.CLOCK
import com.fernandocorreia.khepri.feature.progress.ui.check.form.FakeCaptures
import com.fernandocorreia.khepri.feature.progress.ui.check.form.FakeFormFiles
import com.fernandocorreia.khepri.feature.progress.ui.check.form.NewCheckActions
import com.fernandocorreia.khepri.feature.progress.ui.check.form.NewCheckViewModel
import com.fernandocorreia.khepri.feature.progress.ui.navigation.CheckPages
import com.fernandocorreia.khepri.feature.progress.ui.navigation.InsightsPages
import com.fernandocorreia.khepri.feature.progress.ui.navigation.ProgressEntries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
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
    /** The page draws what it is given; an empty frame will do. */
    private val frames =
        object : PhotoFrames {
            override suspend fun frame(address: String, size: FrameSize) = null
        }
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
            ),
            frames,
            navigator,
            CLOCK,
            bus,
        )
    }
    private val form by lazy {
        NewCheckViewModel(
            NewCheckActions(
                load,
                reader,
                EstimateFromPhotos(repository, noGrace),
                SaveProgressCheck(repository, bus, writes, noGrace, files),
                files,
            ),
            frames,
            navigator,
            CLOCK,
            SavedStateHandle(),
        )
    }

    private fun show() {
        val entries =
            ProgressEntries(
                insights = { error("not here") },
                stats = { error("not here") },
                lift = { error("not here") },
                pages = InsightsPages(),
                checks = CheckPages({ list }, { form }),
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
    fun `a number typed into the form is saved, and the sheet closes over the checks`() {
        show()
        compose.onNodeWithTag("progress-check").assertIsDisplayed()
        tap("progress-new")
        assertEquals(Sheet.NewProgressCheck, top)
        compose.onNodeWithTag("progress-waist").performScrollTo().performTextInput("84.5")
        tap("sheet-save")
        assertEquals(Route.Section("progress-check"), top)
        val saved = CheckDraft(typed = mapOf(Measure.Waist to "84.5"))
        assertEquals(listOf<Any?>(saved to emptyMap<Any, Any>()), repository.sent)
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
