package com.fernandocorreia.khepri

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.common.SessionGateway
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotCache
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.network.di.DefaultClient
import com.fernandocorreia.khepri.core.network.di.StreamingClient
import com.fernandocorreia.khepri.core.session.SessionManager
import com.fernandocorreia.khepri.feature.auth.domain.usecase.SignInWithEmail
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import java.io.File
import javax.inject.Inject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The application graph builds and the shared pieces resolve: no cycle, no missing binding, one session. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class)
class HiltGraphTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var session: SessionManager

    @Inject lateinit var gateway: SessionGateway

    @Inject lateinit var navigator: Navigator

    @Inject lateinit var pendingLinks: PendingLinks

    @Inject lateinit var installers: Set<@JvmSuppressWildcards EntryInstaller>

    @Inject @DefaultClient lateinit var client: OkHttpClient

    @Inject @StreamingClient lateinit var streaming: OkHttpClient

    @Inject lateinit var signIn: SignInWithEmail

    @Inject lateinit var snapshots: SnapshotCache

    @Inject lateinit var cleaners: Set<@JvmSuppressWildcards SignOutCleaner>

    @Before fun inject() = hilt.inject()

    @Test
    fun `the graph resolves, with one session behind the gateway and two clients`() {
        assertSame(session, gateway)
        assertNotSame(client, streaming)
    }

    @Test
    fun `every feature is in the app, and draws its tabs`() {
        // A feature module the app does not depend on builds and passes its own tests, and the app shows the
        // "later phase" placeholder in its place.
        val module = Regex("\"(:feature:[a-z]+:(?:data|ui))\"")
        val included = module.findAll(File("../settings.gradle.kts").readText()).map { it.groupValues[1] }.toSet()
        val depended = module.findAll(File("build.gradle.kts").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(emptySet<String>(), included - depended)
        assertEquals(AppTab.entries.toSet(), installers.flatMap { it.roots.keys }.toSet())
        assertEquals(listOf(AppTab.Today), installers.flatMap { it.floats.keys })
        assertEquals(listOf(AppTab.Progress), installers.flatMap { it.headers.keys })
        assertEquals(1, installers.count { it.shell != null })
        assertEquals(1, installers.count { it.cover != null })
        assertEquals(
            listOf("memories", "decisions"),
            installers.flatMap { it.sections.keys }.filter { it in setOf("memories", "decisions") },
        )
    }

    @Test
    fun `sign-out empties the database and forgets the consent answer and every cached screen's memory`() {
        // Every class that holds account state in memory is listed here: implementing SignOutCleaner without binding
        // it into the set compiles and passes detekt, and leaves the last account's data for the next.
        val kinds = cleaners.map { it::class.java.simpleName }
        val expected =
            listOf(
                "DatabaseCleaner",
                "AiConsentRepositoryImpl",
                "AccountSnapshots",
                "WizardDraftStore",
                "ContentPickedFiles",
                "ContentPhotoCaptures",
                "HeldTraining",
                "AwardsCenter",
                "PhotoLock",
            )
        assertTrue(kinds.toString(), kinds.containsAll(expected))
    }
}
