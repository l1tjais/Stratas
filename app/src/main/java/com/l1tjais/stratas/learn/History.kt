package com.l1tjais.stratas.learn

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * A small diary of finished days (screen time, distracting time, unlocks), kept on the phone.
 * Android forgets app use after about a week; this keeps a year, for progress over time.
 */
object History {
    // Version 2: phone time counted like Samsung's screen time. Days saved by the old count were
    // far too high, so that file is dropped and the days are worked out again.
    private fun file(context: Context): File {
        File(context.filesDir, "screen_history.json").takeIf { it.exists() }?.delete()
        return File(context.filesDir, "screen_history_v2.json")
    }

    @Synchronized
    fun save(context: Context, days: List<DayTotal>) {
        if (days.isEmpty()) return
        val root = load(context)
        days.forEach { d ->
            // While Android still remembers a day, its fresh count replaces what was saved.
            root.put(d.date.toString(), JSONObject().put("screen", d.screenMs).put("distracting", d.distractingMs).put("unlocks", d.unlocks))
        }
        val cutoff = LocalDate.now().minusDays(400).toString()
        root.keys().asSequence().toList().filter { it < cutoff }.forEach { root.remove(it) }
        file(context).writeText(root.toString())
    }

    fun all(context: Context): List<DayTotal> {
        val root = load(context)
        return root.keys().asSequence().sorted().map { k ->
            val o = root.getJSONObject(k)
            DayTotal(LocalDate.parse(k), o.optLong("screen"), o.optLong("distracting"), o.optInt("unlocks"))
        }.toList()
    }

    private fun load(context: Context): JSONObject =
        runCatching { JSONObject(file(context).readText()) }.getOrDefault(JSONObject())
}
