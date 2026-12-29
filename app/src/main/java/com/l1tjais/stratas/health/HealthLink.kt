package com.l1tjais.stratas.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Days
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import kotlin.reflect.KClass

/**
 * Reads steps, sleep, weight and workouts from Health Connect, the place on Android where
 * Samsung Health (and a watch that syncs with it) shares health data. Stratas only reads, never
 * writes, and only what you allowed. What it reads is kept on this phone, next to what you log,
 * without overwriting it.
 */
object HealthLink {
    private const val PROVIDER = "com.google.android.apps.healthdata"

    val STEPS = HealthPermission.getReadPermission(StepsRecord::class)
    val SLEEP = HealthPermission.getReadPermission(SleepSessionRecord::class)
    val WEIGHT = HealthPermission.getReadPermission(WeightRecord::class)
    val EXERCISE = HealthPermission.getReadPermission(ExerciseSessionRecord::class)

    /** What to ask for. Weight is left out when you've hidden it, so Stratas never asks for what it won't use. */
    fun permissions(withWeight: Boolean) = setOfNotNull(STEPS, SLEEP, EXERCISE, WEIGHT.takeIf { withWeight })

    enum class State { Ready, NeedsUpdate, Missing }

    fun state(context: Context): State = when (runCatching { HealthConnectClient.getSdkStatus(context, PROVIDER) }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)) {
        HealthConnectClient.SDK_AVAILABLE -> State.Ready
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> State.NeedsUpdate
        else -> State.Missing
    }

    fun requestContract() = PermissionController.createRequestPermissionResultContract(PROVIDER)

    suspend fun granted(context: Context): Set<String> =
        if (state(context) != State.Ready) emptySet()
        else runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    /** Health Connect's own settings, where you can see and change what each app may read. */
    fun settingsIntent(): Intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** The store page for Health Connect, on phones where it's an app that needs updating. */
    fun updateIntent(): Intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding"))
        .setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** App names for the places data comes from, as people know them. */
    fun sourceName(pkg: String): String = when {
        pkg.startsWith("com.sec.android.app.shealth") || pkg.startsWith("com.samsung.android.wear.shealth") -> "Samsung Health"
        pkg == "com.google.android.apps.fitness" -> "Google Fit"
        pkg.startsWith("com.fitbit") || pkg.startsWith("com.google.android.apps.fitbit") -> "Fitbit"
        pkg.startsWith("com.garmin") -> "Garmin"
        pkg.startsWith("com.xiaomi") || pkg.startsWith("com.mi.health") -> "Mi Fitness"
        pkg.startsWith("com.huawei") -> "Huawei Health"
        pkg == "android" || pkg.startsWith("com.android") || pkg.startsWith("com.google.android.apps.healthdata") -> "your phone"
        else -> "another app"
    }

    private var lastRun = 0L

    /**
     * Reads the last [daysBack] days into [Days], replacing only the shared values for those days.
     * Returns false when nothing could be read (no permission, or Health Connect isn't there).
     * At most once every few minutes unless [force] is set.
     */
    suspend fun sync(context: Context, days: Days, board: Board, daysBack: Int = 30, force: Boolean = false): Boolean {
        if (!force && System.currentTimeMillis() - lastRun < 3 * 60_000) return true
        if (state(context) != State.Ready) return false
        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull() ?: return false
        val have = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        if (have.isEmpty()) return false
        lastRun = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val from = today.minusDays(daysBack.toLong())
        val dates = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.toList()
        val writes = LinkedHashMap<String, String?>()
        val sources = mutableSetOf<String>()
        fun local(i: Instant) = LocalDateTime.ofInstant(i, zone)

        withContext(Dispatchers.IO) {
            // Steps: Health Connect adds up phone and watch without counting the same steps twice.
            if (STEPS in have) runCatching {
                val groups = client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(from.atStartOfDay(), today.plusDays(1).atStartOfDay()), Period.ofDays(1)),
                )
                dates.forEach { writes["$it/${HealthKeys.HC_STEPS}"] = null }
                groups.forEach { g ->
                    val n = g.result[StepsRecord.COUNT_TOTAL] ?: return@forEach
                    if (n > 0) writes["${g.startTime.toLocalDate()}/${HealthKeys.HC_STEPS}"] = n.toString()
                    g.result.dataOrigins.forEach { sources += it.packageName }
                }
            }

            // Sleep: sessions from the night before the first day too, filed under the day you woke up.
            if (SLEEP in have) runCatching {
                val recs = readAll(client, SleepSessionRecord::class, from.minusDays(1).atStartOfDay(zone).toInstant(), Instant.now())
                val awakeStages = setOf(SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED)
                val sessions = recs.map { r ->
                    sources += r.metadata.dataOrigin.packageName
                    SleepSession(local(r.startTime), local(r.endTime), r.stages.filter { it.stage in awakeStages }.map { local(it.startTime) to local(it.endTime) })
                }
                val byDay = nights(sessions)
                dates.forEach { d ->
                    val n = byDay[d]
                    writes["$d/${HealthKeys.HC_SLEEP}"] = n?.minutes?.takeIf { it > 0 }?.toString()
                    writes["$d/${HealthKeys.HC_BED}"] = n?.bed?.toString()?.take(5)
                    writes["$d/${HealthKeys.HC_WAKE}"] = n?.wake?.toString()?.take(5)
                }
            }

            // Weight: the first reading of each day.
            if (WEIGHT in have) runCatching {
                val recs = readAll(client, WeightRecord::class, from.atStartOfDay(zone).toInstant(), Instant.now())
                val readings = recs.map { r -> sources += r.metadata.dataOrigin.packageName; local(r.time) to r.weight.inKilograms.toFloat() }
                val daily = dailyWeights(emptyMap(), readings).toMap()
                dates.forEach { d -> writes["$d/${HealthKeys.HC_WEIGHT}"] = daily[d]?.let { "%.2f".format(java.util.Locale.US, it) } }
            }

            // Workouts, each counted once even when the watch and the phone both have it.
            if (EXERCISE in have) runCatching {
                val recs = readAll(client, ExerciseSessionRecord::class, from.atStartOfDay(zone).toInstant(), Instant.now())
                val byDay = recs.groupBy { local(it.startTime).toLocalDate() }
                dates.forEach { d ->
                    val moves = byDay[d].orEmpty().mapNotNull { r ->
                        sources += r.metadata.dataOrigin.packageName
                        val min = Duration.between(r.startTime, r.endTime).toMinutes().toInt()
                        if (min < 1) null else Move(exerciseName(r.exerciseType, r.title), min, local(r.startTime).toLocalTime().withSecond(0).withNano(0), true)
                    }
                    val kept = mergeMoves(moves, emptyList())
                    writes["$d/${HealthKeys.HC_MOVES}"] = if (kept.isEmpty()) null else org.json.JSONArray(kept.map { m ->
                        org.json.JSONObject().put("type", m.type).put("min", m.minutes.toString()).apply { m.time?.let { put("time", it.toString().take(5)) } }
                    }).toString()
                }
            }
        }

        withContext(Dispatchers.Main) {
            writes.forEach { (k, v) -> if (days[k] != v) days[k] = v }
            board[HealthKeys.LAST_SYNC] = System.currentTimeMillis().toString()
            val names = sources.map(::sourceName).filter { it != "another app" || sources.size == 1 }.distinct()
            if (names.isNotEmpty()) board.setList(HealthKeys.SOURCES, names)
        }
        return true
    }

    private suspend fun <T : Record> readAll(client: HealthConnectClient, type: KClass<T>, start: Instant, end: Instant): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        var pages = 0
        do {
            val res = client.readRecords(ReadRecordsRequest(type, TimeRangeFilter.between(start, end), pageToken = token))
            out += res.records
            token = res.pageToken
            pages++
        } while (token != null && pages < 10)
        return out
    }

    /** A workout's name the way you'd say it. */
    fun exerciseName(type: Int, title: String?): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Run"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swim"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA, ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> "Yoga"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Gym"
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS, ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "Home workout"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hike"
        ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> "Dance"
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> "Stretching"
        ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AMERICAN, ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AUSTRALIAN, ExerciseSessionRecord.EXERCISE_TYPE_SOCCER,
        ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL, ExerciseSessionRecord.EXERCISE_TYPE_TENNIS, ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL,
        ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON, ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS -> "Sport"
        else -> title?.trim()?.takeIf { it.isNotEmpty() && it.length <= 24 } ?: "Workout"
    }
}
