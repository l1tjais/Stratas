package com.l1tjais.stratas.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.CalendarViewWeek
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
    Habits("Habits", Icons.Outlined.Repeat, Area.Habits, Tint.Coral, "Today's habits, one tap each"),
    Water("Water", Icons.Outlined.WaterDrop, Area.Health, Tint.Sky, "Glasses today"),
    Weight("Weight", Icons.Outlined.MonitorWeight, Area.Health, Tint.Rose, "Your trend and your goal"),
    Steps("Steps", Icons.Outlined.DirectionsWalk, Area.Health, Tint.Sky, "Today's steps against your goal"),
    Sleep("Sleep", Icons.Outlined.Bedtime, Area.Health, Tint.Lavender, "Last night, and your week"),
    Money("Money", Icons.Outlined.AccountBalanceWallet, Area.Money, Tint.Gold, "Payday and your daily budget"),
    People("People", Icons.Outlined.People, Area.People, Tint.Rose, "Next birthday, people who matter"),
    Plans("Plans", Icons.Outlined.EventNote, Area.Plans, Tint.Lavender, "Today's plans, and what's waiting"),
    Week("This week", Icons.Outlined.CalendarViewWeek, null, Tint.Lavender, "How full each day is, at a glance"),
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
    Habits("Habits", Area.Habits), Plans("Plans", Area.Plans), Week("Week", null), Mind("Mind", Area.Mind),
    You("You", null);

    /** Today, Life and You can be moved but never removed: Life is where every part of life lives. */
    val removable get() = this != Today && this != Life && this != You
}

/** The tabs you can choose from: the general ones and one per part of life you picked. */
fun availableTabs(a: Answers) = Tab.entries.filter { it.area == null || a.hasArea(it.area) }

/** The bar holds this many tabs at most; everything else lives in Life. */
const val MAX_TABS = 5

/** The bar until you change it: short, and the same for everyone. */
val DefaultTabs = listOf(Tab.Today, Tab.Life, Tab.Progress, Tab.You)

/** Your tabs, in your order. Today and You are always there. */
fun Board.tabs(a: Answers): List<Tab> {
    val saved = if (this[Board.TABS] != null) list(Board.TABS).mapNotNull { n -> Tab.entries.firstOrNull { it.name == n } }
    else DefaultTabs
    var t = saved.filter { it.area == null || a.hasArea(it.area) }.distinct()
    // Lists saved before Today and You could move held only the tabs between them.
    if (Tab.Today !in t) t = listOf(Tab.Today) + t
    if (Tab.You !in t) t = t + Tab.You
    // Life holds every part of life, so it's always in the bar.
    if (Tab.Life !in t) t = t.toMutableList().apply { add(indexOf(Tab.Today) + 1, Tab.Life) }
    return t
}

fun Board.saveTabs(tabs: List<Tab>) = setList(Board.TABS, tabs.map { it.name })

// ---------- Parts of life, in Life ----------

/** A part of life with a page of its own. They all live in Life; any of them can also be pinned to the bar. */
val Tab.isSection get() = area != null || this == Tab.Week

val Tab.tint: Tint
    get() = when (this) {
        Tab.Money -> Tint.Gold
        Tab.Health -> Tint.Sage
        Tab.People -> Tint.Rose
        Tab.Habits -> Tint.Coral
        Tab.Plans, Tab.Week -> Tint.Lavender
        Tab.Mind -> Tint.Sky
        else -> Tint.Gold
    }

/** Whether a part of life is on: picked in setup (or switched on later). Your week is on while plans or habits are. */
fun Board.sectionOn(t: Tab, a: Answers): Boolean = when {
    t.area != null -> a.hasArea(t.area)
    t == Tab.Week -> this["week_off"] == null && (a.hasArea(Area.Plans) || a.hasArea(Area.Habits))
    else -> false
}

/**
 * The parts of life that are on, most important first. Until you arrange them: the part you said to start with,
 * then the ones you rated lowest in setup (where help counts most), then the usual order. Your week follows Plans.
 */
fun Board.sections(a: Answers): List<Tab> {
    val on = Tab.entries.filter { it.isSection && sectionOn(it, a) }
    val saved = list(LIFE_ORDER).mapNotNull { n -> on.firstOrNull { it.name == n } }
    if (saved.isNotEmpty()) return saved + on.filter { it !in saved }
    val focus = on.firstOrNull { it.area?.title == a[Q.FIRST_FOCUS] }
    fun rating(t: Tab) = when (t.area) {
        Area.Money -> a.int("rating_money"); Area.Health -> a.int("rating_health"); Area.People -> a.int("rating_people")
        else -> null
    } ?: 6
    val areas = on.filter { it.area != null && it != focus }.sortedWith(compareBy({ rating(it) }, { it.ordinal }))
    val ordered = listOfNotNull(focus) + areas
    if (Tab.Week !in on) return ordered
    val after = ordered.indexOf(Tab.Plans).takeIf { it >= 0 } ?: ordered.indexOf(Tab.Habits)
    return ordered.toMutableList().apply { add(if (after >= 0) after + 1 else size, Tab.Week) }
}

fun Board.saveSections(order: List<Tab>) = setList(LIFE_ORDER, order.map { it.name })

/** Parts of life that are off. They keep everything you logged and come back as they were. */
fun Board.offSections(a: Answers): List<Tab> = Tab.entries.filter { it.isSection && !sectionOn(it, a) && (it != Tab.Week || a.hasArea(Area.Plans) || a.hasArea(Area.Habits)) }

/** Turns a part of life on or off everywhere: Life, Today's cards, the plus menu, Your day, suggestions. */
fun Board.setSectionOn(t: Tab, a: Answers, on: Boolean) {
    val area = t.area
    if (area != null) {
        if (a.hasArea(area) != on) a.toggle(Q.AREAS, area.name)
    } else if (t == Tab.Week) this["week_off"] = if (on) null else "yes"
    if (!on && t in tabs(a)) saveTabs(tabs(a) - t)
}

private const val LIFE_ORDER = "life_order"

/**
 * Once, for people who arranged their own tabs: the bar becomes the short one, and the old one is kept
 * so a single tap brings it back. Returns nothing; Today shows the choice while "bar_choice" is "ask".
 */
fun Board.calmBar(a: Answers) {
    if (this["bar_v2"] != null) return
    this["bar_v2"] = "yes"
    if (this[Board.TABS] == null) return
    val mine = tabs(a)
    if (mine == DefaultTabs) return
    setList("tabs_before", mine.map { it.name })
    this[Board.TABS] = null
    this["bar_choice"] = "ask"
}

/** The tabs from before the short bar, if there's still a choice to make. */
fun Board.oldTabs(a: Answers): List<Tab>? = if (this["bar_choice"] != "ask") null
else list("tabs_before").mapNotNull { n -> Tab.entries.firstOrNull { it.name == n } }.filter { it.area == null || a.hasArea(it.area) }

fun Board.keepNewBar() { this["bar_choice"] = "new" }
fun Board.keepOldBar(a: Answers) { oldTabs(a)?.let { saveTabs(it) }; this["bar_choice"] = "old" }


