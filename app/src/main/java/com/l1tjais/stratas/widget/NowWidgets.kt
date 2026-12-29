package com.l1tjais.stratas.widget

import com.l1tjais.stratas.people.dayToday
import com.l1tjais.stratas.people.markDay
import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.l1tjais.stratas.MainActivity
import com.l1tjais.stratas.R
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.home.parseTime
import com.l1tjais.stratas.widget.WidgetNow.Action
import com.l1tjais.stratas.widget.WidgetNow.ChipKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** "Your one thing" on the home screen. */
open class NowWidget : AppWidgetProvider() {
    open val cover = false

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = NowWidgets.refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        NowWidgets.refresh(context)

    override fun onDisabled(context: Context) = NowWidgets.refresh(context)
}

/** The same widget, made for the Galaxy Flip's cover screen. */
class CoverWidget : NowWidget() {
    override val cover = true
}

/** Handles taps on the widget that don't need the app: Done, Undo, a glass of water, a habit. */
class WidgetActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val d = Days.get(context)
        when (intent.action?.let { a -> Action.entries.firstOrNull { it.name == a } }) {
            Action.Done -> d.put(Days.ONE_DONE, "yes")
            Action.Undo -> d.put(Days.ONE_DONE, null)
            Action.Water -> d.put(Days.WATER, (d.int(Days.WATER) ?: 0) + 1)
            Action.Habit -> intent.getStringExtra("habit")?.let { h -> if (h !in d.doneHabits()) d.toggleHabit(h) }
            Action.BirthdaySeen -> com.l1tjais.stratas.data.Circle.get(context).let { c -> c.dayToday(d.today())?.let { e -> c.markDay(e, d.today()) } }
            else -> Unit
        }
        // A one thing that is a goal step gets ticked on the goal too.
        runCatching { com.l1tjais.stratas.ui.progress.syncOneThing(com.l1tjais.stratas.data.Goals.get(context), d) }
        NowWidgets.refresh(context)
    }
}

object NowWidgets {
    const val REFRESH = "Refresh"
    private const val GROUND_DP = 52
    private const val ROOT = android.R.id.background

    // Ground and text colors: Daybreak (light) and Dusk (dark), as in the app.
    private class Ground(val bg: Int, val text: Int, val sub: Int, val chip: Int, val blue: Int, val rose: Int)
    private val Light = Ground(0xFFFAF4ED.toInt(), 0xFF33292B.toInt(), 0xFF6F6266.toInt(), 0xFFF1E8DE.toInt(), 0xFF6F8FB0.toInt(), 0xFFC9644F.toInt())
    private val Dark = Ground(0xFF35303F.toInt(), 0xFFF4ECE4.toInt(), 0xFFC6BCC6.toInt(), 0xFF4D4659.toInt(), 0xFF9DB3CF.toInt(), 0xFFE39A86.toInt())

    private val main = Handler(Looper.getMainLooper())
    private val later = Runnable { appContext?.let { refresh(it) } }
    @Volatile private var appContext: Context? = null

    // Kept here so Android doesn't forget the listener.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        main.removeCallbacks(later)
        main.postDelayed(later, 300)
    }

    /** Keeps the widgets in step with the app: whenever you change something in Stratas, they redraw. */
    fun watch(context: Context) {
        appContext = context.applicationContext
        listOf("days", "answers", "people").forEach {
            context.applicationContext.getSharedPreferences(it, Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(listener)
        }
        // Also redraw once when Stratas starts, so an update's new look shows right away.
        main.postDelayed(later, 1500)
    }

    fun refresh(context: Context) {
        val app = context.applicationContext
        appContext = app
        val manager = AppWidgetManager.getInstance(app)
        var any = false
        listOf(NowWidget::class.java to false, CoverWidget::class.java to true).forEach { (cls, cover) ->
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(app, cls)) }.getOrDefault(IntArray(0))
            if (ids.isNotEmpty()) any = true
            val now = WidgetNow.read(app)
            ids.forEach { id ->
                runCatching { manager.updateAppWidget(id, build(app, now, manager.getAppWidgetOptions(id), cover)) }
            }
        }
        scheduleNext(app, any)
    }

    /** Wakes the widget again at the next hour, bedtime or morning, so the sky and words stay right. Never wakes the phone. */
    private fun scheduleNext(context: Context, any: Boolean) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 90, Intent(context, WidgetActions::class.java).setAction(REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (!any) { alarms.cancel(pi); return }
        val a = Answers.get(context)
        val now = LocalDateTime.now()
        val nextHour = now.toLocalDate().atTime(now.hour, 0).plusHours(1)
        val marks = listOfNotNull(parseTime(a[Q.SLEEP]), parseTime(a[Q.WAKE])?.minusHours(1)).map { t ->
            val at = LocalDate.now().atTime(t)
            if (at.isAfter(now)) at else at.plusDays(1)
        }
        val next = (marks + nextHour).min().plusSeconds(5)
        alarms.set(AlarmManager.RTC, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }

    /** Builds the widget for its current size. */
    fun build(context: Context, now: WidgetNow, options: Bundle?, cover: Boolean, theme: String? = Answers.get(context)[Q.THEME], at: LocalTime = LocalTime.now()): RemoteViews {
        val res = context.resources
        val density = res.displayMetrics.density
        val wDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: if (cover) 340 else 320
        val hDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: if (cover) 330 else 170
        val small = hDp < 110 && !cover
        val phase = if (now.kind == WidgetNow.Kind.Late) SkyPhase.Night else SkyPhase.at(at)
        val ink = if (phase.isBright) 0xFF33292B.toInt() else 0xFFFFF7F0.toInt()
        val inkSoft = if (phase.isBright) 0xFF5C4A45.toInt() else 0xFFF3E4DC.toInt()
        val onInk = if (phase.isBright) 0xFFFFF7F0.toInt() else 0xFF33292B.toInt()

        val showGround = !small && if (wDp >= 250) hDp >= 140 else hDp >= 250
        val scale = density.coerceAtMost(2f)
        val radius = res.getDimension(R.dimen.w_radius) / density * scale
        val sky = SkyArt.draw(phase, (wDp * scale).toInt(), (hDp * scale).toInt(), if (showGround) (GROUND_DP * scale).toInt() else 0, scale, radius)

        val v = RemoteViews(context.packageName, if (small) R.layout.widget_small else R.layout.widget_now)
        v.setImageViewBitmap(R.id.w_sky, sky)
        v.setColorStateList(ROOT, "setBackgroundTintList", theme, { ColorStateList.valueOf(it.bg) })
        v.setTextViewText(R.id.w_kicker, now.kicker)
        v.setTextColor(R.id.w_kicker, inkSoft)
        v.setTextViewText(R.id.w_title, now.title)
        v.setTextColor(R.id.w_title, ink)
        v.setOnClickPendingIntent(ROOT, pending(context, Action.Open, cover))
        v.setContentDescription(ROOT, "Stratas. ${now.kicker.lowercase()}: ${now.title}")

        if (small) {
            val tick = now.main?.takeIf { it.check }
            when {
                tick != null -> {
                    v.setImageViewResource(R.id.w_tick, R.drawable.w_circle_empty)
                    v.setOnClickPendingIntent(R.id.w_tick, pending(context, tick.action, cover))
                    v.setContentDescription(R.id.w_tick, "Mark as done")
                }
                now.kind == WidgetNow.Kind.OneDone -> {
                    v.setImageViewResource(R.id.w_tick, R.drawable.w_check_circle)
                    v.setOnClickPendingIntent(R.id.w_tick, pending(context, Action.Undo, cover))
                    v.setContentDescription(R.id.w_tick, "Done. Tap to undo")
                }
                now.kind == WidgetNow.Kind.Pick -> {
                    v.setImageViewResource(R.id.w_tick, R.drawable.w_circle_empty)
                    v.setOnClickPendingIntent(R.id.w_tick, pending(context, Action.Pick, cover))
                    v.setContentDescription(R.id.w_tick, "Pick your one thing")
                }
                else -> v.setViewVisibility(R.id.w_tick, View.GONE)
            }
            v.setInt(R.id.w_tick, "setColorFilter", ink)
            if (now.kind == WidgetNow.Kind.OneDone) v.setTextViewText(R.id.w_title, "Done: ${now.title}")
            return v
        }

        // Bigger widgets (and the cover screen) get bigger words.
        val big = cover || hDp >= 230
        v.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, if (big) 26f else 21f)
        val topDp = hDp - if (showGround) GROUND_DP else 0
        v.setInt(R.id.w_title, "setMaxLines", when { topDp >= 210 -> 3; topDp >= 150 -> 2; else -> 1 })
        val lineRoom = topDp >= 215
        if (now.line != null && lineRoom) {
            v.setTextViewText(R.id.w_line, now.line)
            v.setTextColor(R.id.w_line, inkSoft)
            v.setTextViewTextSize(R.id.w_line, TypedValue.COMPLEX_UNIT_SP, if (big) 14f else 13f)
        } else v.setViewVisibility(R.id.w_line, View.GONE)

        // Buttons on the sky.
        val mainBtn = now.main
        if (mainBtn != null) {
            v.setColorStateList(R.id.w_main, "setBackgroundTintList", ColorStateList.valueOf(ink))
            v.setTextViewText(R.id.w_main_text, mainBtn.text)
            v.setTextColor(R.id.w_main_text, onInk)
            if (mainBtn.check) v.setInt(R.id.w_main_icon, "setColorFilter", onInk) else v.setViewVisibility(R.id.w_main_icon, View.GONE)
            v.setOnClickPendingIntent(R.id.w_main, pending(context, mainBtn.action, cover))
        } else v.setViewVisibility(R.id.w_main, View.GONE)
        // A second button only where there's room for it.
        val altBtn = now.alt?.takeIf { mainBtn == null || wDp >= 230 }
        if (altBtn != null) {
            v.setColorStateList(R.id.w_alt, "setBackgroundTintList", ColorStateList.valueOf(ink))
            v.setTextViewText(R.id.w_alt_text, altBtn.text)
            v.setTextColor(R.id.w_alt_text, ink)
            v.setOnClickPendingIntent(R.id.w_alt, pending(context, altBtn.action, cover))
            if (mainBtn == null) v.setViewLayoutMargin(R.id.w_alt, RemoteViews.MARGIN_START, 0f, TypedValue.COMPLEX_UNIT_DIP)
        } else v.setViewVisibility(R.id.w_alt, View.GONE)
        if (mainBtn == null && altBtn == null) v.setViewVisibility(R.id.w_buttons, View.GONE)
        if (cover) {
            v.setViewVisibility(R.id.w_spacer_high, View.GONE)
            v.setViewVisibility(R.id.w_spacer_low, View.VISIBLE)
            v.setViewLayoutMargin(R.id.w_buttons, RemoteViews.MARGIN_TOP, 18f, TypedValue.COMPLEX_UNIT_DIP)
        }

        // The ground strip: small one-tap things, and how much of the day is left.
        if (!showGround) {
            v.setViewVisibility(R.id.w_ground, View.GONE)
            return v
        }
        val chips = now.chips.take(if (wDp < 250) 1 else 2)
        val chipIds = listOf(Triple(R.id.w_chip1, R.id.w_chip1_icon, R.id.w_chip1_text), Triple(R.id.w_chip2, R.id.w_chip2_icon, R.id.w_chip2_text))
        chipIds.forEachIndexed { i, (box, icon, text) ->
            val chip = chips.getOrNull(i)
            if (chip == null) { v.setViewVisibility(box, View.GONE); return@forEachIndexed }
            v.setColorStateList(box, "setBackgroundTintList", theme, { ColorStateList.valueOf(it.chip) })
            v.setImageViewResource(icon, when (chip.kind) {
                ChipKind.Water -> R.drawable.w_drop
                ChipKind.Habit -> R.drawable.w_circle_empty
                ChipKind.HabitsDone -> R.drawable.w_check_circle
            })
            v.setColorStateList(icon, "setImageTintList", theme, { ColorStateList.valueOf(if (chip.kind == ChipKind.Water) it.blue else it.rose) })
            v.setTextViewText(text, chip.text)
            v.setColorInt(text, "setTextColor", theme) { it.text }
            v.setContentDescription(box, chip.description)
            chip.action?.let { v.setOnClickPendingIntent(box, pending(context, it, cover, chip.arg)) }
        }
        if (now.info != null && chips.size < 2 && !cover) {
            v.setTextViewText(R.id.w_info, now.info)
            v.setColorInt(R.id.w_info, "setTextColor", theme) { it.sub }
        } else v.setTextViewText(R.id.w_info, "")
        return v
    }

    /** Colors that follow the phone's dark mode, unless you picked Dusk or Daybreak in Stratas. */
    private fun RemoteViews.setColorStateList(id: Int, method: String, theme: String?, pick: (Ground) -> ColorStateList) = when (theme) {
        "dark" -> setColorStateList(id, method, pick(Dark))
        "light" -> setColorStateList(id, method, pick(Light))
        else -> setColorStateList(id, method, pick(Light), pick(Dark))
    }

    private fun RemoteViews.setColorInt(id: Int, method: String, theme: String?, pick: (Ground) -> Int) = when (theme) {
        "dark" -> setInt(id, method, pick(Dark))
        "light" -> setInt(id, method, pick(Light))
        else -> setColorInt(id, method, pick(Light), pick(Dark))
    }

    private fun pending(context: Context, action: Action, cover: Boolean, arg: String? = null): PendingIntent {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val code = action.ordinal * 2 + (if (cover) 1 else 0)
        // From the cover screen, anything that needs the app opens on the big screen once you open the phone.
        val options = if (cover) ActivityOptions.makeBasic().setLaunchDisplayId(0).toBundle() else null
        return when (action) {
            Action.Open -> PendingIntent.getActivity(
                context, code, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags, options,
            )
            Action.Pick -> PendingIntent.getActivity(
                context, code, Intent(context, PickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), flags, options,
            )
            else -> PendingIntent.getBroadcast(
                context, code, Intent(context, WidgetActions::class.java).setAction(action.name).putExtra("habit", arg), flags,
            )
        }
    }
}
