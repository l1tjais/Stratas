package com.l1tjais.stratas.limits

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import com.l1tjais.stratas.learn.UsageInsights

/**
 * Notices which app is open, and nothing else: no screen content, no typing.
 * When an app with a limit is open, it counts down its time for the day, gives a gentle
 * heads-up shortly before the end, and covers the app with [BlockActivity] once time is up.
 *
 * Android only lets apps see which app is open through Accessibility settings,
 * which is why this is an accessibility service. You can turn it off there at any time.
 */
class LimitWatcher : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var foreground: String? = null
    private val activityCache = HashMap<String, Boolean>()
    private var lastBlock = 0L to ""
    private var headsUpView: View? = null

    private val timeUp = Runnable { check(fromTimer = true) }
    private val fiveLeft = Runnable { headsUp(5) }
    private val oneLeft = Runnable { headsUp(1) }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString() ?: return
        // Keyboards, pop-ups and the notification shade also open windows: only real app screens count.
        if (!isActivity(pkg, cls)) return
        if (pkg == foreground) return
        foreground = pkg
        cancelTimers()
        check(fromTimer = false)
    }

    private fun check(fromTimer: Boolean) {
        val pkg = foreground ?: return
        val limits = Limits.get(this)
        if (!limits.isLimited(pkg)) return
        if (!UsageInsights.hasAccess(this)) return
        val used = Limits.usedToday(this, pkg)
        val allowed = limits.allowedMillisToday(pkg)
        val left = allowed - used
        if (left <= 0) {
            block(pkg)
            return
        }
        cancelTimers()
        // Android's record can lag a few seconds behind, so the timer checks again rather than trusting itself.
        main.postDelayed(timeUp, left.coerceAtLeast(3_000))
        val total = (limits.minutes[pkg] ?: 0) + limits.extraMinutesToday(pkg)
        if (total >= 20 && left > 5 * 60_000) main.postDelayed(fiveLeft, left - 5 * 60_000)
        if (left > 60_000) main.postDelayed(oneLeft, left - 60_000)
        else if (!fromTimer) headsUp(0)
    }

    private fun block(pkg: String) {
        val now = System.currentTimeMillis()
        if (lastBlock.second == pkg && now - lastBlock.first < 1_500) return
        lastBlock = now to pkg
        removeHeadsUp()
        startActivity(
            Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    /** A small calm note at the top of the screen for a few seconds. [minutes] 0 means "under a minute". */
    private fun headsUp(minutes: Int) {
        val pkg = foreground ?: return
        if (!Limits.get(this).isLimited(pkg)) return
        val name = UsageInsights.label(this, pkg)
        val text = when (minutes) {
            0 -> "Less than a minute left in $name today"
            1 -> "1 minute left in $name today"
            else -> "$minutes minutes left in $name today"
        }
        removeHeadsUp()
        val wm = getSystemService(WindowManager::class.java) ?: return
        val density = resources.displayMetrics.density
        val view = TextView(this).apply {
            this.text = text
            setTextColor(0xFFF4ECE4.toInt())
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding((20 * density).toInt(), (12 * density).toInt(), (20 * density).toInt(), (12 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 24 * density
                setColor(0xF0423C4D.toInt())
                setStroke((1 * density).toInt(), 0x33EDB872)
            }
            alpha = 0f
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (56 * density).toInt()
        }
        runCatching {
            wm.addView(view, params)
            headsUpView = view
            view.animate().alpha(1f).setDuration(300).start()
            main.postDelayed({ if (headsUpView === view) view.animate().alpha(0f).setDuration(400).withEndAction { removeHeadsUp() }.start() }, 4_500)
        }
    }

    private fun removeHeadsUp() {
        val v = headsUpView ?: return
        headsUpView = null
        runCatching { getSystemService(WindowManager::class.java)?.removeView(v) }
    }

    private fun cancelTimers() {
        main.removeCallbacks(timeUp)
        main.removeCallbacks(fiveLeft)
        main.removeCallbacks(oneLeft)
    }

    private fun isActivity(pkg: String, cls: String): Boolean = activityCache.getOrPut("$pkg/$cls") {
        runCatching { packageManager.getActivityInfo(ComponentName(pkg, cls), PackageManager.MATCH_ALL); true }.getOrDefault(false)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        running = false
        cancelTimers()
        removeHeadsUp()
        super.onDestroy()
    }

    companion object {
        /** True while Android has the watcher running. */
        @Volatile var running = false
    }
}
