package com.l1tjais.stratas.learn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Notes how you use Stratas itself: when you open it, how long you stay and which screen you were
 * on when you left. The goal is the opposite of social media: get you what you need, then let you go.
 */
object AppJournal {
    private var openedAt = 0L
    private var screen = "Home"
    private val path = mutableListOf<String>()

    fun opened() {
        openedAt = System.currentTimeMillis()
        path.clear(); path += screen
    }

    fun onScreen(name: String) {
        screen = name
        if (path.lastOrNull() != name) path += name
    }

    @Synchronized
    fun closed(context: Context) {
        if (openedAt == 0L) return
        val visit = JSONObject()
            .put("at", openedAt)
            .put("ms", System.currentTimeMillis() - openedAt)
            .put("left_from", screen)
            .put("path", JSONArray(path.takeLast(8)))
        openedAt = 0L
        val list = load(context)
        list.put(visit)
        // Keep the last 500 visits.
        val trimmed = JSONArray().apply { for (i in maxOf(0, list.length() - 500) until list.length()) put(list.get(i)) }
        file(context).writeText(trimmed.toString())
    }

    data class Summary(val opensPerDay: Float, val averageVisit: Long, val leftFrom: List<Pair<String, Int>>, val visits: Int)

    fun summary(context: Context): Summary? {
        val list = load(context)
        if (list.length() == 0) return null
        val visits = List(list.length()) { list.getJSONObject(it) }
        val first = visits.first().getLong("at")
        val days = ((System.currentTimeMillis() - first) / 86_400_000f).coerceAtLeast(1f)
        return Summary(
            opensPerDay = visits.size / days,
            averageVisit = visits.sumOf { it.getLong("ms") } / visits.size,
            leftFrom = visits.groupingBy { it.getString("left_from") }.eachCount().entries.sortedByDescending { it.value }.take(3).map { it.key to it.value },
            visits = visits.size,
        )
    }

    private fun file(context: Context) = File(context.filesDir, "stratas_visits.json")
    private fun load(context: Context): JSONArray = runCatching { JSONArray(file(context).readText()) }.getOrDefault(JSONArray())
}
