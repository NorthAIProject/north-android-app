package com.fernandocorreia.khepri.spike.health.seeder

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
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
 *     adb shell am start -n .../.SeederActivity --es run ask|all|steps
 */
class SeederActivity : ComponentActivity() {
    private val scope = CoroutineScope(Dispatchers.Main)
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val watch = Device(type = Device.TYPE_WATCH, manufacturer = "Spike", model = "S4")

    /** An app joins the list whose data is added up only when it is allowed on this screen, not by `pm grant`. */
    private val ask = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        Log.i(TAG, "seeder ask: granted ${it.size}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        run(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        run(intent)
    }

    private fun run(intent: Intent) {
        val what = intent.getStringExtra("run") ?: return
        if (what == "ask") return ask.launch(written)
        scope.launch {
            try {
                val today = LocalDate.now(zone)
                val records = when (what) {
                    "steps" -> listOf(steps(LocalDateTime.now(zone).minusMinutes(2), 1, 77))
                    else -> listOf(5L, 45L, 80L).flatMap { day(today.minusDays(it)) } + clocksChanged() + elsewhere(today.minusDays(3))
                }
                val saved = HealthConnectClient.getOrCreate(this@SeederActivity).insertRecords(records)
                Log.i(TAG, "seeded $what: ${saved.recordIdsList.size} of ${records.size}")
            } catch (e: Exception) {
                Log.e(TAG, "seed $what failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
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
        val written = listOf(
            StepsRecord::class, SleepSessionRecord::class, ExerciseSessionRecord::class, HeartRateRecord::class,
            HeartRateVariabilityRmssdRecord::class, ActiveCaloriesBurnedRecord::class, DistanceRecord::class,
            ElevationGainedRecord::class, WeightRecord::class,
        ).map { HealthPermission.getWritePermission(it) }.toSet()
    }
}
