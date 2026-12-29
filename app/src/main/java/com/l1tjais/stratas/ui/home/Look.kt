package com.l1tjais.stratas.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.hasArea
import com.l1tjais.stratas.health.healthHidden

/** Soft sunrise colors you can give the app, or a single card. One shade for Dusk, a deeper one for Daybreak. */
enum class Tint(val label: String, val dark: Color, val light: Color) {
    Gold("Gold", Color(0xFFEDB872), Color(0xFFC77A2E)),
    Coral("Coral", Color(0xFFE39A86), Color(0xFFC9644F)),
    Rose("Rose", Color(0xFFE7A0B5), Color(0xFFB85C7A)),
    Sky("Sky", Color(0xFF9DB3CF), Color(0xFF5679A0)),
    Sage("Sage", Color(0xFFA9C2A0), Color(0xFF5E8A5A)),
    Lavender("Lavender", Color(0xFFB9A6DA), Color(0xFF7D66B0));

    val color: Color @Composable get() = if (Stratas.colors.isDark) dark else light
}

/** Colors for the big main card. "Sky" follows the sky at the top, so it changes through the day. */
enum class Hero(val label: String, val from: Color, val to: Color) {
    Sky("Follow the sky", Color.Unspecified, Color.Unspecified),
    Dawn("Dawn", Color(0xFF8E6A8E), Color(0xFFD98F86)),
    Golden("Golden", Color(0xFFC9784F), Color(0xFFE7AE68)),
    Lilac("Lilac", Color(0xFF6E5F86), Color(0xFFB58AA6)),
    Sea("Sea", Color(0xFF55708F), Color(0xFF8FA9C6)),
    Meadow("Meadow", Color(0xFF55735F), Color(0xFF9CB58F));

    fun colors(phase: SkyPhase): Pair<Color, Color> = if (this == Sky) phase.top to phase.middle else from to to
}

enum class SkySize(val label: String, val dp: Int) { Tall("Tall", 300), Short("Short", 210), Off("Off", 0) }

/** Every card the dashboard can hold. Cards for a part of life only show when you picked that part in setup. */
enum class CardKind(val title: String, val icon: ImageVector, val area: Area?, val tint: Tint, val line: String) {
    Day("Your day", Icons.Outlined.Timeline, null, Tint.Gold, "Your day in one line, from wake-up to bed"),
    ScreenTime("Screen time", Icons.Outlined.PhoneAndroid, null, Tint.Gold, "Today against your goal"),
    Goal("Your 3 months", Icons.Outlined.Flag, null, Tint.Lavender, "Where you're heading, and why"),
    Goals("Goals", Icons.Outlined.TrendingUp, null, Tint.Lavender, "How far along, and the next step"),
    Learning("What I'm learning", Icons.Outlined.Insights, null, Tint.Sky, "Your busiest hour and biggest pull"),
    Habits("Habits", Icons.Outlined.Repeat, Area.Habits, Tint.Coral, "Tick off today's habits"),
    Water("Water", Icons.Outlined.WaterDrop, Area.Health, Tint.Sky, "Glasses today"),
    Weight("Weight", Icons.Outlined.MonitorWeight, Area.Health, Tint.Rose, "Your trend and your goal"),
    Steps("Steps", Icons.Outlined.DirectionsWalk, Area.Health, Tint.Sky, "Today's steps against your goal"),
    Sleep("Sleep", Icons.Outlined.Bedtime, Area.Health, Tint.Lavender, "Last night, and your week"),
    Money("Money", Icons.Outlined.AccountBalanceWallet, Area.Money, Tint.Gold, "Payday and your daily budget"),
    People("People", Icons.Outlined.People, Area.People, Tint.Rose, "Next birthday, people who matter"),
    Plans("Today's plans", Icons.Outlined.EventNote, Area.Plans, Tint.Lavender, "Up to three things for today"),
    Mood("Mood", Icons.Outlined.SelfImprovement, Area.Mind, Tint.Sage, "How you feel today");

    fun available(a: Answers) = area == null || a.hasArea(area)
}

data class Placed(val kind: CardKind, val wide: Boolean, val tint: Tint)

/** The cards on Today, in order. Until you change them, a simple set chosen from your answers. */
fun Board.cards(a: Answers): List<Placed> {
    val saved = list(Board.CARDS).mapNotNull { raw ->
        val p = raw.split('|')
        val kind = CardKind.entries.firstOrNull { it.name == p.getOrNull(0) } ?: return@mapNotNull null
        Placed(kind, p.getOrNull(1) == "wide", Tint.entries.firstOrNull { it.name == p.getOrNull(2) } ?: kind.tint)
    }
    val list = if (this[Board.CARDS] != null) saved else defaultCards(a)
    // A hidden part of health stays hidden on Today too.
    return list.filter { it.kind.available(a) && it.kind.healthPart()?.let { p -> healthHidden(p) } != true }
}

/** Which part of the Health page a card belongs to, so hiding that part hides the card. */
fun CardKind.healthPart(): com.l1tjais.stratas.health.HealthPart? = when (this) {
    CardKind.Weight -> com.l1tjais.stratas.health.HealthPart.Weight
    CardKind.Water -> com.l1tjais.stratas.health.HealthPart.Water
    CardKind.Steps -> com.l1tjais.stratas.health.HealthPart.Steps
    CardKind.Sleep -> com.l1tjais.stratas.health.HealthPart.Sleep
    else -> null
}

/** Once, for layouts arranged before the "Your day" card existed: put it on top, where the day line was. */
fun Board.offerDayCard(a: Answers) {
    if (this["day_card_offered"] != null) return
    this["day_card_offered"] = "yes"
    if (this[Board.CARDS] == null) return
    val now = cards(a)
    if (now.none { it.kind == CardKind.Day }) saveCards(listOf(Placed(CardKind.Day, true, CardKind.Day.tint)) + now)
}

fun Board.saveCards(cards: List<Placed>) =
    set(Board.CARDS, org.json.JSONArray(cards.map { "${it.kind.name}|${if (it.wide) "wide" else "half"}|${it.tint.name}" }).toString())

/** Very little by default: screen time and the one part of life you said to start with. */
fun defaultCards(a: Answers): List<Placed> {
    val focus = when (a[Q.FIRST_FOCUS]) {
        Area.Money.title -> CardKind.Money
        Area.Health.title -> a.list(Q.HEALTH_FOCUS).let { f ->
            when {
                "Lose weight" in f -> CardKind.Weight
                "Move more" in f -> CardKind.Steps
                "Sleep better" in f -> CardKind.Sleep
                else -> CardKind.Water
            }
        }
        Area.People.title -> CardKind.People
        Area.Habits.title -> CardKind.Habits
        Area.Plans.title -> CardKind.Plans
        Area.Mind.title -> CardKind.Mood
        else -> null
    } ?: when {
        else -> CardKind.entries.firstOrNull { it.area != null && it.available(a) } ?: CardKind.Goal
    }
    return listOf(Placed(CardKind.Day, true, CardKind.Day.tint), Placed(CardKind.ScreenTime, false, CardKind.ScreenTime.tint), Placed(focus, false, focus.tint), Placed(CardKind.Goals, true, CardKind.Goals.tint))
}

fun Board.accent(): Tint? = Tint.entries.firstOrNull { it.name == this[Board.ACCENT] }
fun Board.hero(): Hero = Hero.entries.firstOrNull { it.name == this[Board.HERO] } ?: Hero.Sky
fun Board.sky(): SkySize = SkySize.entries.firstOrNull { it.name == this[Board.SKY] } ?: SkySize.Tall

/** The tabs between Today and You. */
enum class Tab(val label: String, val area: Area?) {
    Today("Today", null), Day("Your day", null), Life("Life", null), Progress("Progress", null),
    Money("Money", Area.Money), Health("Health", Area.Health), People("People", Area.People),
    Habits("Habits", Area.Habits), Plans("Plans", Area.Plans), Mind("Mind", Area.Mind),
    You("You", null);

    /** Today and You can be moved but never removed. */
    val removable get() = this != Today && this != You
}

/** The tabs you can choose from: the general ones and one per part of life you picked. */
fun availableTabs(a: Answers) = Tab.entries.filter { it.area == null || a.hasArea(it.area) }

/** Your tabs, in your order. Today and You are always there. */
fun Board.tabs(a: Answers): List<Tab> {
    val saved = if (this[Board.TABS] != null) list(Board.TABS).mapNotNull { n -> Tab.entries.firstOrNull { it.name == n } }
    else listOf(Tab.Today, Tab.Day, Tab.Life, Tab.Progress, Tab.You)
    var t = saved.filter { it.area == null || a.hasArea(it.area) }.distinct()
    // Lists saved before Today and You could move held only the tabs between them.
    if (Tab.Today !in t) t = listOf(Tab.Today) + t
    if (Tab.You !in t) t = t + Tab.You
    return t
}

fun Board.saveTabs(tabs: List<Tab>) = setList(Board.TABS, tabs.map { it.name })

/** Once, for tab lists set before "Your day" existed: add it right after Today. */
fun Board.offerDayTab(a: Answers) {
    if (this["day_tab_offered"] != null) return
    this["day_tab_offered"] = "yes"
    if (this[Board.TABS] == null) return
    val now = tabs(a)
    if (Tab.Day !in now) saveTabs(now.toMutableList().apply { add(indexOf(Tab.Today) + 1, Tab.Day) })
}

/** A habit's usual time ("07:30"), or null for any time of day. */
fun Board.habitTime(habit: String): String? = this["habit_time/$habit"]
fun Board.setHabitTime(habit: String, time: String?) { this["habit_time/$habit"] = time }
