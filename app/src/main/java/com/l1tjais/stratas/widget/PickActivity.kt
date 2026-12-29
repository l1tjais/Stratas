package com.l1tjais.stratas.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.StratasTheme
import com.l1tjais.stratas.ui.home.TextDialog

/**
 * A small window over your home screen to pick (or change) your one thing,
 * straight from the widget, without opening the whole app.
 */
class PickActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val a = Answers.get(applicationContext)
        val d = Days.get(applicationContext)
        setContent {
            val dark = when (a[Q.THEME]) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            StratasTheme(dark) {
                val steps = runCatching { com.l1tjais.stratas.data.Goals.get(applicationContext).nextSteps().map { it.second.text } }.getOrDefault(emptyList())
                val ideas = (steps + com.l1tjais.stratas.data.Plans.get(applicationContext).on(d.today()).filter { !it.done }.map { it.text } + a.list(Q.HABITS_BUILD) + a.list(Q.INSTEAD)).distinct()
                TextDialog("Your one thing today", "Like: go for a run, finish the report", d.text(Days.ONE), ideas) { t ->
                    if (t != null) {
                        d.put(Days.ONE, t); d.put(Days.ONE_DONE, null)
                        runCatching { com.l1tjais.stratas.ui.progress.syncOneThing(com.l1tjais.stratas.data.Goals.get(applicationContext), d) }
                    }
                    NowWidgets.refresh(applicationContext)
                    finish()
                }
            }
        }
    }
}
