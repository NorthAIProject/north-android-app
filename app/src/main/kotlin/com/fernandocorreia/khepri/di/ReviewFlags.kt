package com.fernandocorreia.khepri.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.fernandocorreia.khepri.core.common.review.ReviewRecord
import com.fernandocorreia.khepri.core.common.review.ReviewStore
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** iOS's `review.*` defaults, in the device's own file beside the tour's flag, so they outlive every account. */
class ReviewFlags(private val dataStore: DataStore<Preferences>) : ReviewStore {
    override val record: Flow<ReviewRecord> =
        dataStore.data
            .map { it.read() }
            .catch { if (it is IOException) emit(ReviewRecord(enabled = false)) else throw it }

    override suspend fun update(change: (ReviewRecord) -> ReviewRecord): ReviewRecord? {
        var written: ReviewRecord? = null
        return try {
            dataStore.edit { prefs ->
                val record = change(prefs.read())
                prefs.write(record)
                written = record
            }
            written
        } catch (expected: IOException) {
            null
        }
    }

    private fun Preferences.read() =
        ReviewRecord(
            enabled = this[ENABLED] ?: true,
            firstSeenAt = this[FIRST_SEEN]?.let(Instant::ofEpochMilli),
            successCount = this[SUCCESS_COUNT] ?: 0,
            lastCountedDay = this[LAST_COUNTED_DAY]?.let(LocalDate::ofEpochDay),
            lastPromptAt = this[LAST_PROMPT]?.let(Instant::ofEpochMilli),
            milestones = this[MILESTONES].orEmpty(),
        )

    private fun MutablePreferences.write(record: ReviewRecord) {
        this[ENABLED] = record.enabled
        set(FIRST_SEEN, record.firstSeenAt?.toEpochMilli())
        this[SUCCESS_COUNT] = record.successCount
        set(LAST_COUNTED_DAY, record.lastCountedDay?.toEpochDay())
        set(LAST_PROMPT, record.lastPromptAt?.toEpochMilli())
        this[MILESTONES] = record.milestones
    }

    private fun <T> MutablePreferences.set(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private companion object {
        val ENABLED = booleanPreferencesKey("review_enabled")
        val FIRST_SEEN = longPreferencesKey("review_first_seen_at")
        val SUCCESS_COUNT = intPreferencesKey("review_success_count")
        val LAST_COUNTED_DAY = longPreferencesKey("review_last_counted_day")
        val LAST_PROMPT = longPreferencesKey("review_last_prompt_at")
        val MILESTONES = stringSetPreferencesKey("review_milestones")
    }
}
