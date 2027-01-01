package com.fernandocorreia.khepri.spike.alarms

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.util.Log
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** One alarm asked for: a local time in a zone, never an instant, so that it is worked out again at each arming. */
data class Wanted(val id: Int, val kind: String, val local: LocalDateTime, val zone: ZoneId) {
    val due: Long
        get() = local.atZone(zone).toInstant().toEpochMilli()

    fun line() = "$id|$kind|$local|$zone"

    companion object {
        fun of(line: String): Wanted =
            line.split("|").let { Wanted(it[0].toInt(), it[1], LocalDateTime.parse(it[2]), ZoneId.of(it[3])) }
    }
}

class Alarms(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)
    private val store = File(context.filesDir, "wanted.txt")
    private val still = File(context.filesDir, "no-rearm")

    /** Whether the system's broadcasts set the alarms again; off shows what the system does alone. */
    var rearms: Boolean
        get() = !still.exists()
        set(value) {
            if (value) still.delete() else still.createNewFile()
        }

    fun log(text: String) {
        val line = "${Instant.now()} pid=${Process.myPid()} $text"
        Log.i("S6", line)
        File(context.filesDir, "log.txt").appendText(line + "\n")
    }

    fun all(): List<Wanted> = if (store.exists()) store.readLines().filter { it.isNotBlank() }.map(Wanted::of) else emptyList()

    fun replace(wanted: List<Wanted>) {
        all().forEach { manager.cancel(pending(it)) }
        store.writeText(wanted.joinToString("\n") { it.line() })
        arm("asked")
    }

    fun arm(why: String) {
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        val now = System.currentTimeMillis()
        val ahead = all().filter { it.due > now }
        log("arm why=$why exact=$exact phone=${ZoneId.systemDefault()} ahead=${ahead.size}")
        ahead.forEach { wanted ->
            val at = wanted.due
            val fire = pending(wanted)
            try {
                when (wanted.kind) {
                    "exact" -> manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
                    "idle" -> manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
                    "window" -> manager.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, fire)
                    "set" -> manager.set(AlarmManager.RTC_WAKEUP, at, fire)
                    "deadline" -> manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hop(now, at), fire)
                }
                log("set id=${wanted.id} kind=${wanted.kind} due=${Instant.ofEpochMilli(at)}")
            } catch (refused: SecurityException) {
                log("REFUSED id=${wanted.id} kind=${wanted.kind} ${refused.message?.take(90)}")
            }
        }
    }

    /**
     * When to aim an inexact alarm so that the latest it may come is [due]. The system lets one come later by three
     * quarters of the wait, one hour at most.
     */
    private fun hop(now: Long, due: Long): Long {
        val left = due - now
        val aim = if (left > HOUR + HOUR * 4 / 3) left - HOUR else left * 4 / 7
        log("hop left=${left / 1000}s aim=${aim / 1000}s")
        return now + aim
    }

    /** One that came early waits again; true when it is time. */
    fun isTime(wanted: Wanted): Boolean {
        if (wanted.kind != "deadline" || wanted.due - System.currentTimeMillis() <= EARLY) return true
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hop(System.currentTimeMillis(), wanted.due), pending(wanted))
        return false
    }

    private fun pending(wanted: Wanted): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            wanted.id,
            Intent(context, FireReceiver::class.java).putExtra("line", wanted.line()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private companion object {
        const val HOUR = 3_600_000L
        const val EARLY = 60_000L
    }
}

class FireReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val now = System.currentTimeMillis()
        val wanted = Wanted.of(intent.getStringExtra("line") ?: return)
        val idle = context.getSystemService(PowerManager::class.java).isDeviceIdleMode
        val alarms = Alarms(context)
        if (!alarms.isTime(wanted)) return
        alarms
            .log("FIRED id=${wanted.id} kind=${wanted.kind} late=${now - wanted.due}ms idle=$idle phone=${ZoneId.systemDefault()}")
    }
}

class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarms = Alarms(context)
        val why = intent.action.orEmpty().substringAfterLast('.')
        alarms.log("heard $why rearms=${alarms.rearms}")
        if (alarms.rearms) alarms.arm(why)
    }
}

/**
 * `am start -n …/.AlarmActivity --es zone Asia/Tokyo --es kinds exact,idle,window --el in 720 --ei count 1 --ez rearm true`
 *
 * `in` is seconds from now, turned into the local time of that zone. With `count`, the following ones are a day apart.
 */
class AlarmActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        order(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        order(intent)
    }

    private fun order(intent: Intent) {
        val alarms = Alarms(this)
        val kinds = intent.getStringExtra("kinds")?.split(",") ?: return alarms.log("opened")
        val zone = ZoneId.of(intent.getStringExtra("zone") ?: "Asia/Tokyo")
        alarms.rearms = intent.getBooleanExtra("rearm", true)
        val first = Instant.now().plusSeconds(intent.getLongExtra("in", 720)).atZone(zone).toLocalDateTime().withNano(0)
        val count = intent.getIntExtra("count", 1)
        alarms.replace(
            (0 until count).flatMap { day ->
                kinds.mapIndexed { index, kind ->
                    // "idle@300" is due 300 s from now instead.
                    val own = kind.substringAfter('@', "").toLongOrNull()
                    val at = own?.let { Instant.now().plusSeconds(it).atZone(zone).toLocalDateTime().withNano(0) }
                    Wanted(day * 10 + index, kind.substringBefore('@'), (at ?: first).plusDays(day.toLong()), zone)
                }
            },
        )
    }
}
