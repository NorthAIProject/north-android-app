package com.fernandocorreia.khepri.core.health.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import java.io.IOException
import java.time.Instant
import javax.inject.Provider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What the phone keeps about one account's sync: switches, names of permissions and counts, never a health value. */
@Serializable
internal data class SyncRecord(
    val enabled: Boolean = false,
    /** Every permission the person was ever asked for, allowed or not. */
    val asked: Set<String> = emptySet(),
    /** What was allowed at the last sync. */
    val synced: Set<String> = emptySet(),
    val lastAt: Long? = null,
    val readings: Int = 0,
    val workouts: Int = 0,
    /** Health Connect's own mark at the last sync, to ask what changed since. */
    val mark: String? = null,
) {
    val last: Instant?
        get() = lastAt?.let(Instant::ofEpochMilli)
}

/**
 * One [SyncRecord] an account. A person who signs out takes theirs along; an expired session keeps it, so signing in
 * again goes on where it was. A write lands only while its account is still the one signed in, asked inside the write.
 */
internal class HealthSyncStore(
    private val file: DataStore<Preferences>,
    // A Provider: the session runs this cleaner, so injecting it directly would be a cycle.
    private val signedIn: Provider<SignedInState>,
) : SignOutCleaner {
    fun record(account: String): Flow<SyncRecord> =
        file.data
            .map { read(it, account) }
            .catch { if (it is IOException) emit(SyncRecord()) else throw it }
            .distinctUntilChanged()

    suspend fun update(account: String, change: (SyncRecord) -> SyncRecord): Outcome<Unit> =
        update(account, { signedIn.get().account.value == account }, change)

    /** For an account that [isHere] some other way than signed in. */
    suspend fun update(
        account: String,
        isHere: () -> Boolean,
        change: (SyncRecord) -> SyncRecord,
    ): Outcome<Unit> =
        try {
            var stillHere = false
            file.edit {
                stillHere = isHere()
                if (stillHere) it[key(account)] = json.encodeToString(change(read(it, account)))
            }
            if (stillHere) Outcome.Ok(Unit) else Outcome.Err(AppError.SignedOut)
        } catch (expected: IOException) {
            Outcome.Err(AppError.Storage)
        }

    override suspend fun afterLogout(reason: SignOutReason) {
        if (reason != SignOutReason.Explicit) return
        try {
            file.edit { it.clear() }
        } catch (expected: IOException) {
            // A full or failing disk. The record is tied to the account, so nobody else syncs on it.
        }
    }

    private fun read(stored: Preferences, account: String): SyncRecord =
        try {
            stored[key(account)]?.let { json.decodeFromString<SyncRecord>(it) } ?: SyncRecord()
        } catch (expected: SerializationException) {
            SyncRecord()
        }

    private fun key(account: String) = stringPreferencesKey("health.$account")

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
