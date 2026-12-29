package com.l1tjais.stratas.money

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

private val euroCountries = setOf(
    "AT", "BE", "HR", "CY", "EE", "FI", "FR", "DE", "GR", "IE", "IT", "LV", "LT", "LU", "MT", "NL", "PT", "SK", "SI", "ES", "BG",
)
private val kroneCountries = setOf("SE", "NO", "DK", "IS")

/**
 * How the currency writes its numbers: lei as 1.200, złoty as 1 200, francs as 1’200, dollars as 1,200.
 * For currencies used in many countries (euro, krone), the phone's own country wins when it uses that currency.
 */
fun currencyLocale(cur: String, phone: Locale = Locale.getDefault()): Locale = when (cur.trim().lowercase()) {
    "lei", "ron", "leu" -> Locale.forLanguageTag("ro-RO")
    "€", "eur", "euro" -> if (phone.country in euroCountries) phone else Locale.forLanguageTag("de-DE")
    "$", "usd" -> Locale.US
    "£", "gbp" -> Locale.UK
    "chf", "fr." -> Locale.forLanguageTag("de-CH")
    "zł", "zl", "pln" -> Locale.forLanguageTag("pl-PL")
    "kr", "sek", "nok", "dkk" -> if (phone.country in kroneCountries) phone else Locale.forLanguageTag("sv-SE")
    "ft", "huf" -> Locale.forLanguageTag("hu-HU")
    "kč", "czk" -> Locale.forLanguageTag("cs-CZ")
    "лв", "bgn" -> Locale.forLanguageTag("bg-BG")
    "₹", "inr" -> Locale.forLanguageTag("en-IN")
    "¥", "jpy" -> Locale.JAPAN
    else -> phone
}

/** Symbols written before the number. The euro goes first in English and Dutch, after it elsewhere. */
private fun symbolFirst(cur: String, loc: Locale) = when (cur) {
    "$", "£", "¥", "₹" -> true
    "€" -> loc.language == "en" || loc.language == "nl"
    else -> false
}

/**
 * An amount written the currency's way. Whole numbers by default; [cents] shows two decimals when the
 * amount has any (12,50 lei), which is how spends are listed.
 */
fun formatMoney(v: Double, cur: String, cents: Boolean = false, phone: Locale = Locale.getDefault()): String {
    val loc = currencyLocale(cur, phone)
    val showCents = cents && abs(v - Math.round(v)) >= 0.005 && abs(v) < 100_000
    val nf = NumberFormat.getNumberInstance(loc).apply {
        isGroupingUsed = true
        minimumFractionDigits = if (showCents) 2 else 0
        maximumFractionDigits = if (showCents) 2 else 0
    }
    val n = nf.format(if (showCents) v else Math.round(v).toDouble())
    val c = cur.trim()
    return when {
        c.isEmpty() -> n
        symbolFirst(c, loc) -> if (n.startsWith("-")) "-$c${n.drop(1)}" else "$c$n"
        else -> "$n $c"
    }
}

/** Reads an amount someone typed, with a comma or a dot for decimals, and dots, spaces or commas between thousands. */
fun parseAmount(text: String): Double? {
    val t = text.trim().filterNot { it == ' ' || it == '\u00A0' || it == '\u202F' || it == '’' || it == '\'' }
    if (t.isEmpty() || t.any { !it.isDigit() && it != '.' && it != ',' }) return null
    val dots = t.count { it == '.' }
    val commas = t.count { it == ',' }
    val decimalAt = when {
        dots > 0 && commas > 0 -> maxOf(t.lastIndexOf('.'), t.lastIndexOf(','))
        dots + commas == 1 -> {
            val i = maxOf(t.indexOf('.'), t.indexOf(','))
            // Exactly three digits after a single mark is a thousands mark: 1.200 or 1,200. Money has no third decimal.
            if (t.length - i - 1 == 3 && i > 0) -1 else i
        }
        else -> -1 // the same mark more than once only separates thousands
    }
    val clean = buildString { t.forEachIndexed { i, ch -> if (ch.isDigit()) append(ch) else if (i == decimalAt) append('.') } }
    return clean.toDoubleOrNull()
}

/**
 * Roughly how many units of the currency buy what one euro does, so sliders start in sensible places.
 * Unknown currencies count as 1.
 */
fun currencyScale(cur: String): Float = when (cur.trim().lowercase()) {
    "lei", "ron", "leu" -> 5f
    "zł", "zl", "pln" -> 4f
    "kr", "sek", "nok", "dkk" -> 10f
    "ft", "huf" -> 400f
    "kč", "czk" -> 25f
    "лв", "bgn" -> 2f
    "₹", "inr" -> 90f
    "¥", "jpy" -> 160f
    "₺", "try" -> 35f
    "₴", "uah" -> 45f
    "din", "rsd" -> 117f
    else -> 1f
}

/** A round step for a slider that goes up to [top]: about 100 to 250 stops, in 1, 2 or 5 times a power of ten. */
fun niceStep(top: Float): Float {
    if (top <= 0f) return 1f
    val raw = top / 200f
    val p = 10.0.pow(floor(log10(raw.toDouble()))).toFloat()
    val m = raw / p
    val nice = when { m <= 1f -> 1f; m <= 2f -> 2f; m <= 5f -> 5f; else -> 10f }
    return (nice * p).coerceAtLeast(1f)
}

/** Rounds [v] to a whole number of [step]s. */
fun roundTo(v: Float, step: Float) = (v / step).roundToLong() * step
