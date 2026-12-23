package com.fernandocorreia.khepri.core.database.workout

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import java.time.Instant

/** A workout that is over on the phone and not yet on the server; its session there, if that is known. */
@Entity(tableName = "session_to_end")
public data class SessionToEnd(
    @PrimaryKey val startedAt: Instant,
    val accountId: String,
    val sessionId: String?,
    val endedAt: Instant,
    val movingSeconds: Long,
    val discarded: Boolean,
    /** Its session is gone, and the workout is still to be recorded in its place. */
    val cancelled: Boolean,
)

@Dao
public interface SessionToEndDao {
    @Query("SELECT * FROM session_to_end WHERE accountId = :accountId ORDER BY endedAt")
    public suspend fun read(accountId: String): List<SessionToEnd>

    @Upsert public suspend fun put(session: SessionToEnd)

    @Query("DELETE FROM session_to_end WHERE startedAt = :startedAt") public suspend fun delete(startedAt: Instant)

    @Query("DELETE FROM session_to_end WHERE accountId != :accountId")
    public suspend fun deleteOthers(accountId: String)
}
