package com.fernandocorreia.khepri.core.database.workout

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert

@Dao
public interface WorkoutSnapshotDao {
    @Query("SELECT * FROM workout_snapshot WHERE accountId = :accountId")
    public suspend fun read(accountId: String): WorkoutSnapshot?

    @Upsert public suspend fun put(snapshot: WorkoutSnapshot)

    @Query("DELETE FROM workout_snapshot WHERE accountId = :accountId") public suspend fun delete(accountId: String)

    @Query("DELETE FROM workout_snapshot WHERE accountId != :accountId")
    public suspend fun deleteOthers(accountId: String)
}
