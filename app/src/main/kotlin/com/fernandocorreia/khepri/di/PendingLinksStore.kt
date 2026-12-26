package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.PendingLinks
import java.io.IOException
import kotlinx.coroutines.flow.first

/**
 * Invite and crew-join codes from links, kept on disk until a screen redeems them, so a code opened while signed out
 * survives sign-up and a process kill. One code of each kind, the newest, as iOS keeps one pending invite: links fired
 * at the app cannot grow the file. Not cleared on sign-out (nor on iOS): the next account to sign in redeems it. Other
 * destinations are not kept.
 */
class PendingLinksStore(private val dataStore: DataStore<Preferences>) : PendingLinks {
    override suspend fun put(destination: AppDestination) {
        val line = destination.line() ?: return
        dataStore.edit { prefs ->
            val kind = line.substringBefore(':')
            val others = prefs[key].lines().filterNot { it.substringBefore(':') == kind }
            prefs[key] = (others + line).joinToString("\n")
        }
    }

    /** An unreadable file gives nothing: a lost invite code is better than a crash at sign-in. */
    override suspend fun waiting(): List<AppDestination> =
        try {
            dataStore.data.first()[key].lines().mapNotNull(::destination)
        } catch (expected: IOException) {
            emptyList()
        }

    /** A code that cannot be removed is redeemed again another day, which the server takes. */
    override suspend fun remove(destination: AppDestination) {
        try {
            dataStore.edit { prefs -> prefs[key] = (prefs[key].lines() - destination.line()).joinToString("\n") }
        } catch (expected: IOException) {
            return
        }
    }

    private fun String?.lines(): List<String> = this?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()

    private fun AppDestination.line(): String? =
        when (this) {
            is AppDestination.Invite -> "$INVITE$code"
            is AppDestination.CrewJoin -> "$CREW$code"
            else -> null
        }

    private fun destination(line: String): AppDestination? =
        when {
            line.startsWith(INVITE) -> AppDestination.Invite(line.removePrefix(INVITE))
            line.startsWith(CREW) -> AppDestination.CrewJoin(line.removePrefix(CREW))
            else -> null
        }

    private companion object {
        val key = stringPreferencesKey("pending_links")
        const val INVITE = "invite:"
        const val CREW = "crew:"
    }
}
