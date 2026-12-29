package com.fernandocorreia.khepri

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.navigation.DeepLinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LinkIntentTest {
    private fun view(link: String) = Intent(Intent.ACTION_VIEW, Uri.parse(link))

    @Test
    fun `a view intent carries its link, a replay from recents and a launch do not`() {
        assertEquals("khepri://more", LinkIntent.link(view("khepri://more")))
        assertNull(LinkIntent.link(view("khepri://more").addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)))
        assertNull(LinkIntent.link(Intent(Intent.ACTION_MAIN)))
    }

    @Test
    fun `a used intent has no link left`() {
        assertNull(LinkIntent.link(LinkIntent.consumed(view("khepri://more"))))
    }

    @Test
    fun `only an own web link goes to a browser, never back to the app`() {
        val browser = LinkIntent.browser(view("https://kheprios.com/app/unknown"))
        assertEquals("https", browser?.selector?.data?.scheme)
        assertNull(browser?.selector?.data?.host)
        assertEquals("https://kheprios.com/app/unknown", browser?.dataString)
        assertEquals(
            "https://rumosol.com/app/unknown",
            LinkIntent.browser(view("https://rumosol.com/app/unknown"))?.dataString,
        )
        assertNull(LinkIntent.browser(view("khepri://nowhere")))
        assertNull(LinkIntent.browser(view("https://rumosol.com.evil.example/app")))
        assertNull(LinkIntent.browser(view("https://evil.example/app")))
    }

    @Test
    fun `the manifest takes web links on every host the parser knows`() {
        val packages = ApplicationProvider.getApplicationContext<Context>().packageManager
        fun opens(link: String) =
            packages.queryIntentActivities(view(link).addCategory(Intent.CATEGORY_BROWSABLE), 0).any {
                it.activityInfo.name == MainActivity::class.java.name
            }
        DeepLinkParser.webHosts.forEach { host ->
            assertTrue(host, opens("https://$host/app/training"))
            assertTrue(host, opens("https://$host/i/k7m2p9qx4r"))
            assertFalse(host, opens("https://$host/privacy"))
        }
        assertFalse(opens("https://evil.example/app"))
    }

    @Test
    fun `a link is used once, by the navigator or a browser, and dropped either way`() {
        val opened = mutableListOf<String>()
        val started = mutableListOf<Intent>()
        fun consume(link: String, known: Boolean) =
            LinkIntent.consume(
                view(link),
                {
                    opened += it
                    known
                },
                { started += it },
            )

        assertNull(consume("khepri://more", known = true).data)
        assertEquals(listOf("khepri://more"), opened)
        assertEquals(emptyList<Intent>(), started)

        assertNull(consume("https://kheprios.com/i/short", known = false).data)
        assertEquals("https://kheprios.com/i/short", started.single().dataString)

        consume("https://evil.example/i/short", known = false)
        assertEquals(1, started.size)

        val launch = Intent(Intent.ACTION_MAIN)
        assertEquals(launch, LinkIntent.consume(launch, { error("no link") }, { error("no link") }))
    }
}
