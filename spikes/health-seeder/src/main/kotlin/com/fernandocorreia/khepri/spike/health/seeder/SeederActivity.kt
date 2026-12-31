package com.fernandocorreia.khepri.spike.health.seeder

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Pressure
import androidx.health.connect.client.units.Volume
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Writes made-up health data, as a watch's app would.
 *
 *     adb shell am start -n .../.SeederActivity --es run ask|all|yesterday|steps|workouts
 *
 * `yesterday` asks first, then writes one day with every kind the app reads (Track H1). `workouts` asks to read, then
 * says how many workouts the app named in `of` saved in the last five minutes, as any other app would see them
 * (Track H3). The rest is what S4 tried.
 */
class SeederActivity : ComponentActivity() {
    private val scope = CoroutineScope(Dispatchers.Main)
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val watch = Device(type = Device.TYPE_WATCH, manufacturer = "Spike", model = "S4")

    /** An app joins the list whose data is added up only when it is allowed on this screen, not by `pm grant`. */
    private val ask = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        say("allowed ${it.size} of ${written.size}")
        if (it.size == written.size && intent.getStringExtra("run") == "yesterday") seed("yesterday")
    }

    private val askToRead = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        count(intent.getStringExtra("of").orEmpty())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        run(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        run(intent)
    }

    private fun run(intent: Intent) {
        val what = intent.getStringExtra("run") ?: return
        when (what) {
            "ask", "yesterday" -> ask.launch(written)
            "workouts" -> askToRead.launch(setOf(HealthPermission.getReadPermission(ExerciseSessionRecord::class)))
            else -> seed(what)
        }
    }

    private fun seed(what: String) {
        scope.launch {
            try {
                val today = LocalDate.now(zone)
                val records = when (what) {
                    "yesterday" -> day(today.minusDays(1)) + therest(today.minusDays(1))
                    "steps" -> listOf(steps(LocalDateTime.now(zone).minusMinutes(2), 1, 77))
                    else -> listOf(5L, 45L, 80L).flatMap { day(today.minusDays(it)) } + clocksChanged() + elsewhere(today.minusDays(3))
                }
                val client = HealthConnectClient.getOrCreate(this@SeederActivity)
                if (what == "yesterday") {
                    // Run again, that day or a later one, it must leave one day: a first sync reads the last 30, and a
                    // night starts the evening before. Only this app's own are deleted.
                    val since = today.minusDays(32).atStartOfDay(zone).toInstant()
                    kinds.forEach { client.deleteRecords(it, TimeRangeFilter.after(since)) }
                }
                val saved = client.insertRecords(records)
                say("seeded $what: ${saved.recordIdsList.size} of ${records.size}")
            } catch (e: Exception) {
                Log.e(TAG, "seed $what failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }

    private fun count(app: String) {
        scope.launch {
            try {
                val since = TimeRangeFilter.after(Instant.now().minus(Duration.ofMinutes(5)))
                val found = HealthConnectClient.getOrCreate(this@SeederActivity)
                    .readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, since, setOf(DataOrigin(app))))
                    .records
                say("saved: ${found.size}, strength ${found.count { it.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING }}")
            } catch (e: Exception) {
                Log.e(TAG, "count failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }

    /** In the log, and as the title, where a flow reads it. */
    private fun say(result: String) {
        Log.i(TAG, result)
        title = result
    }

    /** One day of someone with a watch: a night that ends that morning, steps, and a run. */
    private fun day(day: LocalDate): List<Record> {
        val bed = day.minusDays(1).atTime(23, 0)
        val up = day.atTime(7, 0)
        val run = day.atTime(18, 0)
        val ran = run.plusMinutes(30)
        fun stage(fromHour: Long, toHour: Long, type: Int) =
            SleepSessionRecord.Stage(at(bed.plusHours(fromHour)), at(bed.plusHours(toHour)), type)
        return listOf(
            steps(day.atTime(12, 0), 10, 1000),
            SleepSessionRecord(
                startTime = at(bed), startZoneOffset = offset(bed), endTime = at(up), endZoneOffset = offset(up),
                metadata = Metadata.autoRecorded(watch),
                stages = listOf(
                    stage(0, 3, SleepSessionRecord.STAGE_TYPE_LIGHT),
                    stage(3, 5, SleepSessionRecord.STAGE_TYPE_DEEP),
                    stage(5, 6, SleepSessionRecord.STAGE_TYPE_AWAKE),
                    stage(6, 8, SleepSessionRecord.STAGE_TYPE_REM),
                ),
            ),
            HeartRateVariabilityRmssdRecord(at(up), offset(up), 42.0, Metadata.autoRecorded(watch)),
            WeightRecord(at(up), offset(up), Mass.kilograms(70.0), Metadata.manualEntry()),
            ExerciseSessionRecord(
                startTime = at(run), startZoneOffset = offset(run), endTime = at(ran), endZoneOffset = offset(ran),
                metadata = Metadata.activelyRecorded(watch),
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ),
            HeartRateRecord(
                startTime = at(run), startZoneOffset = offset(run), endTime = at(ran), endZoneOffset = offset(ran),
                samples = listOf(120L, 150L, 180L).mapIndexed { i, bpm -> HeartRateRecord.Sample(at(run.plusMinutes(i * 10L)), bpm) },
                metadata = Metadata.activelyRecorded(watch),
            ),
            DistanceRecord(at(run), offset(run), at(ran), offset(ran), Length.meters(5000.0), Metadata.activelyRecorded(watch)),
            ElevationGainedRecord(at(run), offset(run), at(ran), offset(ran), Length.meters(40.0), Metadata.activelyRecorded(watch)),
            ActiveCaloriesBurnedRecord(at(run), offset(run), at(ran), offset(ran), Energy.kilocalories(300.0), Metadata.activelyRecorded(watch)),
        )
    }

    /** The kinds S4 never saw work, and a ride whose distance is not walked. */
    @OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)
    private fun therest(day: LocalDate): List<Record> {
        val eight = day.atTime(8, 0)
        val nine = day.atTime(9, 0)
        val ten = day.atTime(10, 0)
        fun auto() = Metadata.autoRecorded(watch)
        return listOf(
            FloorsClimbedRecord(at(eight), offset(eight), at(nine), offset(nine), 12.0, auto()),
            RestingHeartRateRecord(at(eight), offset(eight), 52, auto()),
            Vo2MaxRecord(at(eight), offset(eight), auto(), 41.5, Vo2MaxRecord.MEASUREMENT_METHOD_OTHER),
            RespiratoryRateRecord(at(eight), offset(eight), 14.2, auto()),
            OxygenSaturationRecord(at(eight), offset(eight), Percentage(97.0), auto()),
            BloodPressureRecord(at(eight), offset(eight), auto(), Pressure.millimetersOfMercury(121.0), Pressure.millimetersOfMercury(79.0)),
            HydrationRecord(at(eight), offset(eight), at(nine), offset(nine), Volume.milliliters(1500.0), auto()),
            NutritionRecord(
                startTime = at(eight), startZoneOffset = offset(eight), endTime = at(nine), endZoneOffset = offset(nine), metadata = auto(),
                energy = Energy.kilocalories(2000.0), protein = Mass.grams(120.0), totalCarbohydrate = Mass.grams(210.0), totalFat = Mass.grams(70.0),
                vitaminA = Mass.micrograms(900.0), vitaminC = Mass.milligrams(90.0), vitaminD = Mass.micrograms(20.0),
            ),
            MindfulnessSessionRecord(
                startTime = at(eight), startZoneOffset = offset(eight), endTime = at(eight.plusMinutes(10)), endZoneOffset = offset(eight), metadata = auto(),
                mindfulnessSessionType = MindfulnessSessionRecord.MINDFULNESS_SESSION_TYPE_MEDITATION,
            ),
            ExerciseSessionRecord(
                startTime = at(nine), startZoneOffset = offset(nine), endTime = at(ten), endZoneOffset = offset(ten),
                metadata = Metadata.activelyRecorded(watch), exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
            ),
            DistanceRecord(at(nine), offset(nine), at(ten), offset(ten), Length.meters(20_000.0), Metadata.activelyRecorded(watch)),
        )
    }

    /** Half an hour into the 25-hour day in Europe, half an hour before its end, and just after it. */
    private fun clocksChanged(): List<Record> {
        val day = LocalDate.of(2026, 10, 25)
        return listOf(steps(day.atTime(0, 30), 10, 11), steps(day.atTime(23, 30), 10, 22), steps(day.plusDays(1).atTime(0, 30), 10, 44))
    }

    /** Walked at 05:00 in Tokyo, which is 20:00 the evening before in Lisbon. */
    private fun elsewhere(day: LocalDate): List<Record> {
        val tokyo = ZoneOffset.ofHours(9)
        val start = day.atTime(5, 0)
        return listOf(
            StepsRecord(start.toInstant(tokyo), tokyo, start.plusMinutes(10).toInstant(tokyo), tokyo, 500, Metadata.autoRecorded(watch)),
        )
    }

    private fun steps(start: LocalDateTime, minutes: Long, count: Long): StepsRecord {
        val end = start.plusMinutes(minutes)
        return StepsRecord(at(start), offset(start), at(end), offset(end), count, Metadata.autoRecorded(watch))
    }

    private fun at(local: LocalDateTime) = local.atZone(zone).toInstant()

    private fun offset(local: LocalDateTime) = local.atZone(zone).offset

    private companion object {
        const val TAG = "S4"
        @OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)
        val kinds = listOf(
            StepsRecord::class, SleepSessionRecord::class, ExerciseSessionRecord::class, HeartRateRecord::class,
            HeartRateVariabilityRmssdRecord::class, ActiveCaloriesBurnedRecord::class, DistanceRecord::class,
            ElevationGainedRecord::class, WeightRecord::class, FloorsClimbedRecord::class, RestingHeartRateRecord::class,
            Vo2MaxRecord::class, RespiratoryRateRecord::class, OxygenSaturationRecord::class, BloodPressureRecord::class,
            HydrationRecord::class, NutritionRecord::class, MindfulnessSessionRecord::class,
        )
        val written = kinds.map { HealthPermission.getWritePermission(it) }.toSet()
    }
}
