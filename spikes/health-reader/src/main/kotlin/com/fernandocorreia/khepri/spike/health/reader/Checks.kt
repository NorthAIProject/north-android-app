package com.fernandocorreia.khepri.spike.health.reader

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.changes.UpsertionChange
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
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import kotlin.reflect.KClass
import kotlinx.coroutines.CancellationException

const val TAG = "S4"

class Checks(private val context: Context) {
    private val client by lazy { HealthConnectClient.getOrCreate(context) }
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** The only things kept on disk: one changes token per type. No health data. */
    private val tokens = context.getSharedPreferences("tokens", Context.MODE_PRIVATE)

    suspend fun run(what: String) {
        when (what) {
            "status" -> status()
            "read" -> { records(StepsRecord::class); records(SleepSessionRecord::class); records(ExerciseSessionRecord::class); records(HeartRateVariabilityRmssdRecord::class) }
            "days" -> days()
            "workout" -> workout()
            "token" -> tokenTypes.forEach { type -> say("token ${type.simpleName}") { newToken(type); "stored" } }
            "changes" -> tokenTypes.forEach { changes(it) }
            "badtoken" -> say("bad token") { client.getChanges("not-a-token").let { "changes ${it.changes.size}, expired ${it.changesTokenExpired}" } }
            "write" -> write()
        }
    }

    @OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)
    private suspend fun status() {
        val sdk = HealthConnectClient.getSdkStatus(context)
        Log.i(TAG, "status: Android API ${Build.VERSION.SDK_INT}, sdk status $sdk (3 is available)")
        if (sdk != HealthConnectClient.SDK_AVAILABLE) return
        val flags = mapOf(
            "background" to HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND,
            "history" to HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY,
            "mindfulness" to HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION,
        )
        flags.forEach { (name, flag) ->
            Log.i(TAG, "feature $name: ${client.features.getFeatureStatus(flag) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE}")
        }
        say("granted") { client.permissionController.getGrantedPermissions().map { it.substringAfterLast('.') }.sorted().toString() }
    }

    /** How many of a type the last 90 days show, and how many days old each is. */
    private suspend fun <T : Record> records(type: KClass<T>) = say("read ${type.simpleName}") {
        val now = Instant.now()
        val found = client.readRecords(ReadRecordsRequest(type, TimeRangeFilter.between(now.minus(Duration.ofDays(90)), now))).records
        "${found.size}, days old ${found.map { Duration.between(started(it), now).toDays() }.sortedDescending()}"
    }

    /** Steps for each local day, the way the server keys them, and the same days added up between instants. */
    private suspend fun days() {
        val today = LocalDate.now(zone)
        val range = TimeRangeFilter.between(today.minusDays(89).atStartOfDay(), today.plusDays(1).atStartOfDay())
        say("days by period") {
            client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL), range, Period.ofDays(1)))
                .mapNotNull { bucket -> bucket.result[StepsRecord.COUNT_TOTAL]?.let { "${bucket.startTime}=$it" } }.toString()
        }
        say("days by instant") {
            (0L..89L).mapNotNull { back ->
                val day = today.minusDays(back)
                val whole = TimeRangeFilter.between(day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant())
                client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), whole))[StepsRecord.COUNT_TOTAL]?.let { "$day=$it" }
            }.reversed().toString()
        }
    }

    /** What a session carries: its own figures, over its own time and from its own app. */
    private suspend fun workout() = say("workout") {
        val now = Instant.now()
        val sessions = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(now.minus(Duration.ofDays(29)), now))).records
        sessions.map { session ->
            val origin = session.metadata.dataOrigin
            val sum = client.aggregate(
                AggregateRequest(
                    setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX, DistanceRecord.DISTANCE_TOTAL, ElevationGainedRecord.ELEVATION_GAINED_TOTAL, ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                    TimeRangeFilter.between(session.startTime, session.endTime),
                    setOf(origin),
                ),
            )
            "type ${session.exerciseType} ours ${origin.packageName == context.packageName} hr ${sum[HeartRateRecord.BPM_AVG]}/${sum[HeartRateRecord.BPM_MAX]} " +
                "m ${sum[DistanceRecord.DISTANCE_TOTAL]?.inMeters} up ${sum[ElevationGainedRecord.ELEVATION_GAINED_TOTAL]?.inMeters} kcal ${sum[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories}"
        }.toString()
    }

    private suspend fun newToken(type: KClass<out Record>) {
        val token = client.getChangesToken(ChangesTokenRequest(setOf(type)))
        tokens.edit().putString(type.simpleName, token).apply()
    }

    private suspend fun changes(type: KClass<out Record>) = say("changes ${type.simpleName}") {
        var token = tokens.getString(type.simpleName, null) ?: return@say "no token yet"
        var theirs = 0
        var ours = 0
        do {
            val page = client.getChanges(token)
            if (page.changesTokenExpired) return@say "expired"
            page.changes.filterIsInstance<UpsertionChange>().forEach {
                if (it.record.metadata.dataOrigin.packageName == context.packageName) ours++ else theirs++
            }
            token = page.nextChangesToken
        } while (page.hasMore)
        tokens.edit().putString(type.simpleName, token).apply()
        "theirs $theirs, ours $ours"
    }

    /** A strength workout finished in the app; the same one twice, to see that its id keeps it single. */
    private suspend fun write() = say("write") {
        val end = Instant.now().minusSeconds(60)
        val start = end.minus(Duration.ofMinutes(45))
        val offset = zone.rules.getOffset(end)
        val phone = androidx.health.connect.client.records.metadata.Device(type = androidx.health.connect.client.records.metadata.Device.TYPE_PHONE)
        val session = ExerciseSessionRecord(
            startTime = start, startZoneOffset = offset, endTime = end, endZoneOffset = offset,
            metadata = Metadata.activelyRecorded(phone, clientRecordId = "s4-workout", clientRecordVersion = 1),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        )
        val first = client.insertRecords(listOf(session)).recordIdsList
        val again = client.insertRecords(listOf(session)).recordIdsList
        "saved, same record when saved twice: ${first == again}"
    }

    private fun started(record: Record): Instant = when (record) {
        is StepsRecord -> record.startTime
        is SleepSessionRecord -> record.startTime
        is ExerciseSessionRecord -> record.startTime
        is HeartRateVariabilityRmssdRecord -> record.time
        else -> Instant.now()
    }

    private suspend fun say(name: String, check: suspend () -> String) {
        try {
            Log.i(TAG, "$name: ${check()}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "$name: REFUSED ${e.javaClass.simpleName}: ${e.message?.take(160)}")
        }
    }

    companion object {
        private val tokenTypes = listOf(StepsRecord::class, SleepSessionRecord::class)
        private val read = listOf(
            StepsRecord::class, SleepSessionRecord::class, ExerciseSessionRecord::class, HeartRateRecord::class,
            HeartRateVariabilityRmssdRecord::class, ActiveCaloriesBurnedRecord::class, DistanceRecord::class,
            ElevationGainedRecord::class, WeightRecord::class,
        )

        val permissions: Set<String> = read.map { HealthPermission.getReadPermission(it) }.toSet() +
            HealthPermission.getWritePermission(ExerciseSessionRecord::class) +
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY +
            HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
    }
}
