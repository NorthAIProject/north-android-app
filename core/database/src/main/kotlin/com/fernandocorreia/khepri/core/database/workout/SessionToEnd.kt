package com.fernandocorreia.khepri.core.database.workout

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import java.time.Instant

/** A session of the server's whose workout is over on the phone, and which the server has not ended yet. */
@Entity(tableName = "session_to_end")
public data class SessionToEnd(
    @PrimaryKey val sessionId: String,
    val accountId: String,
    val startedAt: Instant,
    val endedAt: Instant,
    val movingSeconds: Long,
    val discarded: Boolean,
)

@Dao
public interface SessionToEndDao {
    @Query("SELECT * FROM session_to_end WHERE accountId = :accountId ORDER BY endedAt")
    public suspend fun read(accountId: String): List<SessionToEnd>

    @Upsert public suspend fun put(session: SessionToEnd)

    @Query("DELETE FROM session_to_end WHERE sessionId = :sessionId") public suspend fun delete(sessionId: String)

    @Query("DELETE FROM session_to_end WHERE accountId != :accountId")
    public suspend fun deleteOthers(accountId: String)
}
