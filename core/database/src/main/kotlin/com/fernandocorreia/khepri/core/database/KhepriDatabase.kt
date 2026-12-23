package com.fernandocorreia.khepri.core.database

import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.fernandocorreia.khepri.core.database.snapshot.CachedSnapshot
import com.fernandocorreia.khepri.core.database.snapshot.SnapshotDao
import com.fernandocorreia.khepri.core.database.workout.SessionToEnd
import com.fernandocorreia.khepri.core.database.workout.SessionToEndDao
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshot
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshotDao

/** The app's one database, `khepri.db`. Every table holds account data; [DatabaseCleaner] says when each is emptied. */
@Database(
    entities = [CachedSnapshot::class, WorkoutSnapshot::class, SessionToEnd::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@ColumnTypeConverters(InstantColumns::class)
public abstract class KhepriDatabase : RoomDatabase() {
    public abstract fun snapshots(): SnapshotDao

    public abstract fun workouts(): WorkoutSnapshotDao

    public abstract fun sessionsToEnd(): SessionToEndDao

    public companion object {
        public const val FILE_NAME: String = "khepri.db"
    }
}
