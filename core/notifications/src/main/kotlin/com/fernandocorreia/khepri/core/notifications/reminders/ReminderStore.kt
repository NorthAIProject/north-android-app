package com.fernandocorreia.khepri.core.notifications.reminders

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.common.ReminderChoice
import com.fernandocorreia.khepri.core.common.ReminderSchedule
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.TimedSession
import java.io.IOException
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Provider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What [account] is reminded of, and up to when its reminders were dealt with. */
internal data class Followed(val account: String, val schedule: ReminderSchedule, val dealtWith: Instant)

/**
 * All that the alarms are set from, so that a restart needs neither the network nor the session. What is followed
 * belongs to the account and goes at sign-out; the choice is the phone's and stays.
 */
internal class ReminderStore(
    private val file: DataStore<Preferences>,
    // A Provider: the session runs the cleaner that holds this store, so injecting it directly would be a cycle.
    private val signedIn: Provider<SignedInState>,
) {
    private val stored: Flow<Preferences> =
        file.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val choice: Flow<ReminderChoice> =
        stored
            .map { ReminderChoice(it[ENABLED] ?: true, it[LEAD] ?: ReminderChoice.DEFAULT_LEAD) }
            .distinctUntilChanged()

    suspend fun choose(choice: ReminderChoice) = change {
        it[ENABLED] = choice.enabled
        it[LEAD] = choice.leadMinutes
    }

    suspend fun followed(): Followed? = read(stored.first())

    /** [schedule] in the place of what was there; nothing of it is told that was due by [now]. */
    suspend fun follow(account: String, schedule: ReminderSchedule, now: Instant) = change {
        // Asked inside the write: a sign-out clears the account first and this file after.
        if (signedIn.get().account.value == account) {
            val dealtWith = maxOf(now, read(it)?.dealtWith ?: now)
            it[FOLLOWED] = Json.encodeToString(StoredSchedule.of(Followed(account, schedule, dealtWith)))
        }
    }

    suspend fun dealtWith(upTo: Instant) = change { held ->
        read(held)?.let { held[FOLLOWED] = Json.encodeToString(StoredSchedule.of(it.copy(dealtWith = upTo))) }
    }

    suspend fun forget() = change { it -= FOLLOWED }

    /** A full or failing disk loses the change: the alarms of this process are still right. */
    private suspend fun change(edit: (MutablePreferences) -> Unit) {
        try {
            file.edit { edit(it) }
        } catch (expected: IOException) {
            // See above.
        }
    }

    private fun read(preferences: Preferences): Followed? =
        try {
            preferences[FOLLOWED]?.let { Json.decodeFromString<StoredSchedule>(it).toFollowed() }
        } catch (expected: SerializationException) {
            null
        } catch (expected: DateTimeException) {
            null
        }

    private companion object {
        val ENABLED = booleanPreferencesKey("enabled")
        val LEAD = intPreferencesKey("lead_minutes")
        val FOLLOWED = stringPreferencesKey("followed")
    }
}

/** ISO texts, as they read on the wire. */
@Serializable
private data class StoredSchedule(
    val account: String,
    val zone: String,
    val dealtWith: Long,
    val sessions: List<StoredSession>,
) {
    fun toFollowed() =
        Followed(
            account,
            ReminderSchedule(sessions.map(StoredSession::toSession), ZoneId.of(zone)),
            Instant.ofEpochMilli(dealtWith),
        )

    companion object {
        fun of(followed: Followed) =
            StoredSchedule(
                followed.account,
                followed.schedule.zone.id,
                followed.dealtWith.toEpochMilli(),
                followed.schedule.sessions.map(StoredSession::of),
            )
    }
}

/** With a [date] once, without one every [weekday] of a plan. */
@Serializable
private data class StoredSession(
    val focus: String,
    val time: String,
    val date: String? = null,
    val weekday: Int = 1,
    val planId: String = "",
    val dayIndex: Int = 0,
    val opensWith: String? = null,
) {
    fun toSession(): TimedSession =
        if (date != null) TimedSession.Dated(focus, LocalTime.parse(time), LocalDate.parse(date))
        else TimedSession.Weekly(focus, LocalTime.parse(time), DayOfWeek.of(weekday), planId, dayIndex, opensWith)

    companion object {
        fun of(session: TimedSession): StoredSession =
            when (session) {
                is TimedSession.Dated -> StoredSession(session.focus, "${session.time}", "${session.date}")
                is TimedSession.Weekly ->
                    StoredSession(
                        session.focus,
                        "${session.time}",
                        weekday = session.weekday.value,
                        planId = session.planId,
                        dayIndex = session.dayIndex,
                        opensWith = session.opensWith,
                    )
            }
    }
}
