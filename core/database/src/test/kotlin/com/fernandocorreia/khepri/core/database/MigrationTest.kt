package com.fernandocorreia.khepri.core.database

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandocorreia.khepri.core.database.snapshot.CachedSnapshot
import com.fernandocorreia.khepri.core.database.workout.SessionToEnd
import com.fernandocorreia.khepri.core.database.workout.WorkoutSnapshot
import java.io.File
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Opens a database of each earlier version, made from its exported schema; Room checks the tables it ends with. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `version 1 keeps what it had and can hold a workout`() = runTest {
        val file = context.getDatabasePath("migration.db").apply { parentFile?.mkdirs() }
        create(1, file, "INSERT INTO snapshots VALUES ('a', 'today', '{}', 0)")
        val database =
            Room.databaseBuilder(context, KhepriDatabase::class.java, file.name)
                .setDriver(AndroidSQLiteDriver())
                .build()
        assertEquals(
            CachedSnapshot("a", "today", "{}", Instant.EPOCH),
            database.snapshots().observe("a", "today").first(),
        )
        val workout = WorkoutSnapshot("a", 1, Instant.EPOCH, "{}")
        database.workouts().put(workout)
        assertEquals(workout, database.workouts().read("a"))
        val session = SessionToEnd(Instant.EPOCH, "a", "s1", Instant.EPOCH, 60, discarded = false, cancelled = false)
        database.sessionsToEnd().put(session)
        assertEquals(listOf(session), database.sessionsToEnd().read("a"))
        database.close()
    }

    private fun create(version: Int, file: File, vararg rows: String) {
        val schema = File("schemas/${KhepriDatabase::class.qualifiedName}/$version.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        val tables = database.getValue("entities").jsonArray.map { it.jsonObject }
        val connection = AndroidSQLiteDriver().open(file.path)
        tables.forEach { connection.execSQL(it.text("createSql").replace("\${TABLE_NAME}", it.text("tableName"))) }
        database.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
        rows.forEach { connection.execSQL(it) }
        connection.execSQL("PRAGMA user_version = $version")
        connection.close()
    }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
}
