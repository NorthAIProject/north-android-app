package com.fernandocorreia.khepri.core.database.workout

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import java.time.Instant

/** The workout an account has under way, as [json] in the shape numbered [version], last changed at [savedAt]. */
@Entity(tableName = "workout_snapshot")
public data class WorkoutSnapshot(
    @PrimaryKey val accountId: String,
    val version: Int,
    val savedAt: Instant,
    val json: String,
)
