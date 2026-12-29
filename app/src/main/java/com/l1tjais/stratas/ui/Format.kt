package com.l1tjais.stratas.ui

/** 4h 12m, 35m, under a minute. */
fun duration(ms: Long): String {
    val min = ms / 60_000
    return when {
        min < 1 -> "under a minute"
        min < 60 -> "${min}m"
        min % 60 == 0L -> "${min / 60}h"
        else -> "${min / 60}h ${min % 60}m"
    }
}

/** 22 becomes "22:00 to 23:00". */
fun hourName(h: Int): String = "%02d:00 to %02d:00".format(h, (h + 1) % 24)
