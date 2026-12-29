package com.l1tjais.stratas.limits

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.StratasTheme
import com.l1tjais.stratas.ui.home.accent

/** The same dark or light look and accent color as the rest of Stratas. */
@Composable
fun LimitsTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val answers = remember { Answers.get(context.applicationContext) }
    val board = remember { Board.get(context.applicationContext) }
    val dark = when (answers[Q.THEME]) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    StratasTheme(dark, board.accent()?.let { if (dark) it.dark else it.light }, content)
}

/** 45 min, 1 h, 1 h 30 min. */
fun minutesText(m: Int): String = when {
    m < 60 -> "$m min"
    m % 60 == 0 -> "${m / 60} h"
    else -> "${m / 60} h ${m % 60} min"
}
