package com.l1tjais.stratas.ui.home

import com.l1tjais.stratas.people.dayToday
import com.l1tjais.stratas.people.headline
import com.l1tjais.stratas.people.markDay
import com.l1tjais.stratas.people.nudge
import com.l1tjais.stratas.people.reachOnToday
import com.l1tjais.stratas.people.today
import com.l1tjais.stratas.people.lastWords
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SkyScene
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.duration
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Today: the sky, one main card with the one thing that matters now, and a few small cards.
 * Then it ends, so you can put the phone down.
 */
@Composable
fun TodayScreen(board: Board, phase: SkyPhase, editing: Boolean, onEditing: (Boolean) -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    SkyPage(
        board = board,
        phase = phase,
        kicker = "${today(env.days.today())} · ${phase.label()}",
        title = greeting() + (env.answers.name?.let { ", $it" } ?: ""),
        tall = true,
        action = {
            IconButton({ onEditing(!editing) }) {
                Icon(if (editing) Icons.Outlined.CheckCircle else Icons.Outlined.Tune, if (editing) "Done" else "Arrange cards", tint = it)
            }
        },
    ) {
        AnimatedContent(editing, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "edit") { edit ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val cards = board.cards(env.answers)
                if (edit) {
                    EditCards(board) { onEditing(false) }
                } else {
                    AnimatedVisibility(visible, enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 6 }) {
                        HeroCard(board.hero(), phase, cards.none { it.kind == CardKind.Day })
                    }
                    CardGrid(cards)
                    Spacer(Modifier.height(4.dp))
                    Text("That's all for now.", style = MaterialTheme.typography.bodyMedium, color = c.subtext, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/**
 * The sky across the top with a title on it, then the page's cards, starting on the hills.
 * [content] is laid out in a column with the screen's side margins.
 */
@Composable
fun SkyPage(
    board: Board,
    phase: SkyPhase,
    kicker: String?,
    title: String,
    tall: Boolean = false,
    action: (@Composable (tint: Color) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Stratas.colors
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val size = board.sky()
    val skyDp = when {
        size == SkySize.Off -> 0
        tall -> size.dp
        else -> (size.dp * 0.62f).toInt()
    }
    val onSky = if (skyDp == 0) c.text else if (phase.isBright) Color(0xFF33292B) else Color(0xFFFFF7F0)
    val onSkySoft = if (skyDp == 0) c.subtext else if (phase.isBright) Color(0xFF5C4A45) else Color(0xFFF3E4DC)
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(scroll)) {
        Box {
            if (skyDp > 0) {
                val env = LocalEnv.current
                val context = androidx.compose.ui.platform.LocalContext.current
                // Tap the sky to hear what grew there and why.
                SkyScene(
                    phase,
                    c.background,
                    Modifier.fillMaxWidth().height(skyDp.dp + topInset).clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { android.widget.Toast.makeText(context, skyStory(env.answers, env.days, env.insights), android.widget.Toast.LENGTH_LONG).show() },
                    life = skyLife(env.answers, env.days, env.insights),
                )
            }
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 18.dp)
                    .padding(top = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(top = 6.dp)) {
                        if (kicker != null) {
                            Text(kicker, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = onSkySoft)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(title, style = MaterialTheme.typography.headlineMedium, color = onSky)
                    }
                    action?.invoke(onSky)
                }
                // The first card sits on the hills.
                val headerDp = if (kicker != null) 76 else 58
                Spacer(Modifier.height((skyDp - headerDp - 80).coerceAtLeast(18).dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                Spacer(Modifier.height(24.dp + LocalBarSpace.current))
            }
        }
    }
        // Once the page scrolls, a strip in the sky's top color sits behind the clock and icons, so they stay readable.
        // As the sky scrolls away, the strip turns from the sky's color into the page's own, so it blends in.
        val density = androidx.compose.ui.platform.LocalDensity.current
        val shown = if (skyDp == 0) 1f else (scroll.value / with(density) { 48.dp.toPx() }).coerceIn(0f, 1f)
        val gone = if (skyDp == 0) 1f else (scroll.value / with(density) { (skyDp.dp + topInset).toPx() }).coerceIn(0f, 1f)
        val solid = lerp(phase.top, c.background, gone)
        // The clock and icons follow whatever is behind them: the sky until it scrolls away, then the page.
        val pale = if (shown < 0.5f) null else solid.luminance() > 0.5f
        androidx.compose.runtime.SideEffect { TopBar.pale = pale }
        if (shown > 0f) {
            val strip = solid.copy(alpha = shown)
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(topInset).background(strip))
                // A soft fade under the strip, so cards slide away under it instead of being cut by a hard line.
                Box(Modifier.fillMaxWidth().height(18.dp).background(Brush.verticalGradient(listOf(strip, strip.copy(alpha = 0f)))))
            }
        }
    }
}

/** What sits behind the clock and status icons on the main screen: null while it's the sky, else whether it's pale. */
object TopBar {
    var pale by mutableStateOf<Boolean?>(null)
}

/** Cards two by two. Half cards next to each other always get the same height. */
@Composable
fun CardGrid(cards: List<Placed>) {
    val env = LocalEnv.current
    val rows = buildList<List<Placed>> {
        var i = 0
        while (i < cards.size) {
            val p = cards[i]
            if (!p.wide && i + 1 < cards.size && !cards[i + 1].wide) { add(listOf(p, cards[i + 1])); i += 2 } else { add(listOf(p)); i++ }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { row ->
            // Side-by-side cards share one height; a card alone just takes the height it needs.
            val pair = row.size == 2
            Row(Modifier.fillMaxWidth().then(if (pair) Modifier.height(IntrinsicSize.Min) else Modifier), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { p ->
                    DashCard(p.kind, p.tint, Modifier.weight(1f).then(if (pair) Modifier.fillMaxHeight() else Modifier), onClick = p.kind.tapTarget()?.let { t -> { env.openTab(t) } }) {
                        CardBody(p.kind, p.wide)
                    }
                }
                // A half card on its own keeps its size, with room beside it.
                if (row.size == 1 && !row[0].wide) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---------- The main card ----------

private enum class NowKind { Late, Morning, Soon, One, OverGoal, Reach, Evening, Wrapped, Birthday, OneDone, Pick }

private class Now(
    val kind: NowKind, val label: String, val icon: ImageVector, val title: String, val line: String?,
    val step: Pair<com.l1tjais.stratas.data.Goal, com.l1tjais.stratas.data.Step>? = null,
    val entry: DayEntry? = null,
    val event: com.l1tjais.stratas.people.Event? = null,
    val reach: com.l1tjais.stratas.people.Reach? = null,
)

/** Picks the one thing that matters right now, from your answers, your day and your phone time. */
@Composable
private fun rememberNow(): Now {
    val env = LocalEnv.current
    val a = env.answers
    val d = env.days
    val now = LocalTime.now()
    val wake = parseTime(a[Q.WAKE]) ?: LocalTime.of(7, 0)
    val sleep = parseTime(a[Q.SLEEP]) ?: LocalTime.of(23, 0)
    val one = d.text(Days.ONE)
    val oneDone = d.text(Days.ONE_DONE) == "yes"
    val todayMs = env.insights?.today?.screenMs
    val goalMs = a.float(Q.SCREEN_GOAL)?.let { (it * 3_600_000).toLong() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val circle = com.l1tjais.stratas.data.Circle.get(context)
    val bday = circle.dayToday(d.today())
    // Someone to say hello to, at a good moment: awake for a while, not at work, not about to sleep.
    val reach = if (a.hasArea(Area.People) && env.board.reachOnToday && goodTimeToReach(a, now, wake, sleep, d.today()))
        circle.today(d.today(), now)?.takeIf { it.kind == com.l1tjais.stratas.people.ReachKind.Due } else null
    val goals = com.l1tjais.stratas.data.Goals.get(context)
    val day = buildDay(env, env.board)
    // Something with a set time in the next 45 minutes, like a plan or a habit.
    val soon = day.next?.takeIf { it.tickable && (it.time ?: 0) - day.now in 0..45 }
    val nextLater = day.next?.takeIf { it != soon }
    return when {
        isLate(now, wake, sleep) -> Now(NowKind.Late, "Bedtime", Icons.Outlined.Bedtime, "It's past your bedtime", "Sleep beats scrolling. Everything will still be here tomorrow.")
        bday != null -> Now(NowKind.Birthday, "Today", Icons.Outlined.Cake, bday.headline(), bday.nudge(), event = bday)
        morningDue(a, d, now) -> Now(
            NowKind.Morning, "Good morning", Icons.Outlined.WbTwilight, "Plan your day in 30 seconds",
            "How you slept and your one thing" + (if (a.hasArea(Area.Plans)) ", plus anything else on today." else "."),
        )
        eveningDue(a, d, now) -> Now(NowKind.Evening, "This evening", Icons.Outlined.Bedtime, "How did today go?", "A 30-second look back before bed.")
        soon != null -> {
            val inMin = (soon.time ?: 0) - day.now
            Now(
                NowKind.Soon, "Coming up", soon.icon, soon.label,
                "At ${hhmm(soon.time ?: 0)}, " + (if (inMin <= 1) "right about now." else "in $inMin min."),
                entry = soon,
            )
        }
        one != null && !oneDone -> Now(
            NowKind.One, "Your one thing", Icons.Outlined.Flag, one,
            "Do this and today counts." + (nextLater?.let { " Next on your day: ${it.label} at ${hhmm(it.time ?: 0)}." } ?: ""),
        )
        todayMs != null && goalMs != null && todayMs > goalMs -> Now(
            NowKind.OverGoal, "Phone time", Icons.Outlined.PhoneAndroid, "You're over today's phone goal",
            "Your goal was ${duration(goalMs)}. Put it down now and the rest of the day is yours.",
        )
        reach != null -> Now(
            NowKind.Reach, "Say hello", Icons.Outlined.WavingHand, "Reach out to ${reach.person.name}",
            reach.person.lastWords(d.today()) + ". " + reach.line + (reach.ask?.let { " Ask about: ${it.text}." } ?: ""), reach = reach,
        )
        d.text(Days.EVENING) == "done" -> {
            val did = doneThings(a, d, env.insights, d.today()).size
            Now(NowKind.Wrapped, "Today", Icons.Outlined.CheckCircle, "Today's wrapped up", (if (did > 0) "You did $did ${if (did == 1) "thing" else "things"} today, and your sky shows it. " else "") + "Rest well.")
        }
        one != null -> Now(NowKind.OneDone, "Your one thing", Icons.Outlined.CheckCircle, "Done: $one", "That was the big one. The rest is a bonus.")
        else -> goals.nextSteps().firstOrNull()?.let { step ->
            // A goal's next step is the natural one thing for today.
            Now(NowKind.Pick, "Your next step", Icons.Outlined.Flag, step.second.text, "Toward “${step.first.title}”. Make it your one thing today?", step)
        } ?: Now(NowKind.Pick, "Right now", Icons.Outlined.WbTwilight, "What's the one thing that matters today?", "Pick one. Stratas keeps it here until it's done.")
    }
}

/**
 * A good moment to suggest saying hello: two hours after waking, at least an hour and a half
 * before bed, and not during work hours on a work day.
 */
private fun goodTimeToReach(a: com.l1tjais.stratas.data.Answers, now: LocalTime, wake: LocalTime, sleep: LocalTime, today: java.time.LocalDate): Boolean {
    val m = now.hour * 60 + now.minute
    val w = wake.hour * 60 + wake.minute + 120
    var s = sleep.hour * 60 + sleep.minute - 90
    if (s <= w) s += 1440
    val mm = if (m < w && m + 1440 <= s) m + 1440 else m
    if (mm !in w..s) return false
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val ws = parseTime(a[Q.WORK_START])
    val we = parseTime(a[Q.WORK_END])
    if (days[today.dayOfWeek.value - 1] in a.list(Q.WORK_DAYS) && ws != null && we != null) {
        val atWork = if (ws.isBefore(we)) !now.isBefore(ws) && now.isBefore(we) else !now.isBefore(ws) || now.isBefore(we)
        if (atWork) return false
    }
    return true
}

fun parseTime(s: String?): LocalTime? = s?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

/** True between your bedtime and an hour before you wake up. */
fun isLate(now: LocalTime, wake: LocalTime, sleep: LocalTime): Boolean {
    val until = wake.minusHours(1)
    // Bedtime an hour or less before waking leaves no night to speak of (rather than an endless one).
    if (sleep == until) return false
    return if (sleep.isBefore(until)) !now.isBefore(sleep) && now.isBefore(until)
    else !now.isBefore(sleep) || now.isBefore(until)
}

@Composable
private fun HeroCard(hero: Hero, phase: SkyPhase, showDayLine: Boolean) {
    val env = LocalEnv.current
    val d = env.days
    val (from, to) = hero.colors(phase)
    val light = lerp(from, to, 0.5f).luminance() > 0.5f
    val ink = if (light) Color(0xFF33292B) else Color(0xFFFFF7F0)
    val soft = ink.copy(alpha = 0.78f)
    val now = rememberNow()
    val goals = com.l1tjais.stratas.data.Goals.get(androidx.compose.ui.platform.LocalContext.current)
    var picking by remember { mutableStateOf(false) }
    var moment by remember { mutableStateOf<Moment?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(from, to)))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(30.dp))
            .padding(22.dp)
            .animateContentSize(),
    ) {
        val day = buildDay(env, env.board)
        val ticks = day.tickables
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionLabel(now.label, now.icon, color = soft) }
            // How much of today's list is done, at a glance. Tapping opens your whole day.
            // When the "Your day" card is on Today it already shows this, so the main card leaves it out.
            if (showDayLine && ticks.isNotEmpty() && now.kind != NowKind.Late) {
                Ring(
                    ticks.count { it.done }.toFloat() / ticks.size, ink.copy(alpha = 0.9f), 46.dp, 4.dp, ink.copy(alpha = 0.18f),
                    modifier = Modifier.clip(CircleShape).clickable { env.openTab(Tab.Day) },
                ) { Text("${ticks.count { it.done }}/${ticks.size}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp), color = ink) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(now.title, style = MaterialTheme.typography.headlineSmall, color = ink)
        now.line?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = soft)
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (now.kind) {
                NowKind.Late -> HeroButton("Good night", ink, from, env.close)
                NowKind.Birthday -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val circle = com.l1tjais.stratas.data.Circle.get(context)
                    HeroButton(if (now.event?.kind == com.l1tjais.stratas.people.EventKind.Birthday) "Wished them" else "Celebrated", ink, from) { now.event?.let { circle.markDay(it, d.today()) } }
                    now.event?.person?.phone?.let { phone -> HeroGhost("Call", ink) { com.l1tjais.stratas.ui.people.dial(context, phone) } }
                }
                NowKind.Reach -> now.reach?.let { r ->
                    val context = androidx.compose.ui.platform.LocalContext.current
                    com.l1tjais.stratas.ui.people.ReachButtons(
                        r, d.today(), onPlan = { env.openPeople(com.l1tjais.stratas.ui.people.PeopleSheet.Plan(r.person.id)) },
                        primary = { t, f -> HeroButton(t, ink, from, f) }, secondary = { t, f -> HeroGhost(t, ink, f) },
                    ) { msg -> android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show() }
                }
                NowKind.One -> {
                    HeroButton("Done", ink, from) { d.put(Days.ONE_DONE, "yes"); com.l1tjais.stratas.ui.progress.oneThingDone(goals, d, true) }
                    HeroGhost("Change", ink) { picking = true }
                }
                NowKind.OverGoal -> HeroButton("Put the phone down", ink, from, env.close)
                NowKind.Soon -> {
                    HeroButton("Done", ink, from) { now.entry?.toggle?.invoke() }
                    HeroGhost("See your day", ink) { env.openTab(Tab.Day) }
                }
                NowKind.OneDone -> {
                    HeroButton("Put the phone down", ink, from, env.close)
                    HeroGhost("Undo", ink) { d.put(Days.ONE_DONE, null); com.l1tjais.stratas.ui.progress.oneThingDone(goals, d, false) }
                }
                NowKind.Pick -> if (now.step != null) {
                    HeroButton("Do this today", ink, from) { com.l1tjais.stratas.ui.progress.makeOneThing(d, now.step.first, now.step.second) }
                    HeroGhost("Other", ink) { picking = true }
                } else HeroButton("Pick it", ink, from) { picking = true }
                NowKind.Morning -> {
                    HeroButton("Start", ink, from) { moment = Moment.Morning }
                    HeroGhost("Skip", ink) { d.put(Days.MORNING, "skipped") }
                }
                NowKind.Evening -> {
                    HeroButton("Look back", ink, from) { moment = Moment.Evening }
                    HeroGhost("Skip", ink) { d.put(Days.EVENING, "skipped") }
                }
                NowKind.Wrapped -> HeroButton("Put the phone down", ink, from, env.close)
            }
        }
        // The day line moves into the "Your day" card when that card is on Today.
        if (showDayLine) {
            Spacer(Modifier.height(18.dp))
            DayLine(ink, soft)
        }
    }
    moment?.let { m -> MomentSheet(m) { moment = null } }
    if (picking) {
        val a = env.answers
        val ideas = (goals.nextSteps().map { it.second.text } + d.plans().mapNotNull { it["text"] } + a.list(Q.HABITS_BUILD) + a.list(Q.INSTEAD)).distinct()
        TextDialog("Your one thing today", "Like: go for a run, finish the report", d.text(Days.ONE), ideas) { t ->
            picking = false
            if (t != null) { d.put(Days.ONE, t); d.put(Days.ONE_DONE, null); com.l1tjais.stratas.ui.progress.linkOneThing(goals, d, t) }
        }
    }
}

@Composable
private fun HeroButton(text: String, ink: Color, under: Color, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(ink).clickable(onClick = onClick).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = if (ink.luminance() > 0.5f) Color(0xFF33292B) else Color(0xFFFFF7F0)) }
}

@Composable
private fun HeroGhost(text: String, ink: Color, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, ink.copy(alpha = 0.4f), RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = ink) }
}

/** Your day from waking up to bedtime, with a little sun where you are now. */
@Composable
private fun DayLine(ink: Color, soft: Color) {
    val a = LocalEnv.current.answers
    val wake = parseTime(a[Q.WAKE]) ?: LocalTime.of(7, 0)
    val sleep = parseTime(a[Q.SLEEP]) ?: LocalTime.of(23, 0)
    val now = LocalTime.now()
    val total = Duration.between(wake, sleep).let { if (it.isNegative || it.isZero) it.plusHours(24) else it }.toMinutes().toFloat()
    val gone = Duration.between(wake, now).let { if (it.isNegative) it.plusHours(24) else it }.toMinutes().toFloat()
    val f = (gone / total).coerceIn(0f, 1f)
    val left = (total - gone).toLong()
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val y = size.height / 2
        val r = size.height / 2
        drawLine(ink.copy(alpha = 0.25f), Offset(r, y), Offset(size.width - r, y), 4.dp.toPx(), StrokeCap.Round)
        val x = r + (size.width - 2 * r) * f
        drawLine(ink.copy(alpha = 0.85f), Offset(r, y), Offset(x, y), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(Color(0xFFF6D58E), r, Offset(x, y))
    }
    Spacer(Modifier.height(6.dp))
    Row {
        Text(a[Q.WAKE] ?: "07:00", style = MaterialTheme.typography.bodySmall, color = soft)
        Text(
            when {
                f >= 1f || left <= 0 -> "Your day is done"
                left < 60 -> "$left min left of your day"
                else -> "${left / 60}h ${left % 60}m left of your day"
            },
            style = MaterialTheme.typography.bodySmall,
            color = soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        Text(a[Q.SLEEP] ?: "23:00", style = MaterialTheme.typography.bodySmall, color = soft)
    }
}

// ---------- Arranging cards ----------

@Composable
private fun EditCards(board: Board, onDone: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val cards = board.cards(env.answers)
    fun save(list: List<Placed>) = board.saveCards(list)

    StratasCard {
        Text("Arrange Today", style = MaterialTheme.typography.titleLarge, color = c.text)
        Spacer(Modifier.height(4.dp))
        Text(
            "Move cards up or down, make them half or full width, give each a color, or hide them. The main card always stays on top.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.subtext,
        )
    }
    if (cards.isEmpty()) Text("No cards below the main card. Add some from the list.", color = c.subtext, modifier = Modifier.padding(horizontal = 6.dp))
    cards.forEachIndexed { i, p ->
        EditRow(
            p,
            canUp = i > 0,
            canDown = i < cards.lastIndex,
            onUp = { save(cards.toMutableList().apply { add(i - 1, removeAt(i)) }) },
            onDown = { save(cards.toMutableList().apply { add(i + 1, removeAt(i)) }) },
            onWide = { w -> save(cards.mapIndexed { j, q -> if (j == i) q.copy(wide = w) else q }) },
            onTint = { save(cards.mapIndexed { j, q -> if (j == i) q.copy(tint = Tint.entries[(q.tint.ordinal + 1) % Tint.entries.size]) else q }) },
            onHide = { save(cards.filterIndexed { j, _ -> j != i }) },
        )
    }

    val hidden = CardKind.entries.filter { k -> k.available(env.answers) && cards.none { it.kind == k } }
    if (hidden.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        SectionLabel("Add a card")
        hidden.forEach { k ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.card).clickable { save(cards + Placed(k, false, k.tint)) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(k.icon, null, tint = k.tint.color, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(k.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text(k.line, style = MaterialTheme.typography.bodySmall, color = c.subtext)
                }
                Icon(Icons.Outlined.Add, "Add", tint = c.accent)
            }
        }
    }
    Text(
        "Cards for money, health, people and more appear when you pick those parts of life in your answers.",
        style = MaterialTheme.typography.bodySmall,
        color = c.subtext,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AccentButton("Done", onDone)
        SoftButton("Back to simple", { board[Board.CARDS] = null })
    }
}

@Composable
private fun EditRow(p: Placed, canUp: Boolean, canDown: Boolean, onUp: () -> Unit, onDown: () -> Unit, onWide: (Boolean) -> Unit, onTint: () -> Unit, onHide: () -> Unit) {
    val c = Stratas.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).border(1.dp, c.line, RoundedCornerShape(24.dp)).padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(p.kind.icon, null, tint = p.tint.color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(p.kind.title, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
            IconButton(onHide) { Icon(Icons.Outlined.Close, "Hide ${p.kind.title}", tint = c.subtext) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RoundIcon(Icons.Outlined.ArrowUpward, "Move up", canUp, onUp)
            RoundIcon(Icons.Outlined.ArrowDownward, "Move down", canDown, onDown)
            Spacer(Modifier.width(4.dp))
            Segment("Half", !p.wide) { onWide(false) }
            Segment("Full", p.wide) { onWide(true) }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClickLabel = "Change color", onClick = onTint).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(p.tint.color))
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = Stratas.colors
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(c.chip).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (enabled) c.text else c.subtext.copy(alpha = 0.35f), modifier = Modifier.size(18.dp)) }
}

@Composable
private fun Segment(text: String, on: Boolean, onClick: () -> Unit) {
    val c = Stratas.colors
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) c.accent else c.chip).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
    ) { Text(text, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = if (on) c.onAccent else c.text) }
}

// ---------- Words ----------

fun today(day: LocalDate = LocalDate.now()): String =
    day.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())).uppercase(Locale.getDefault())

fun SkyPhase.label(): String = when (this) {
    SkyPhase.EarlyMorning -> "EARLY MORNING"
    SkyPhase.Midday -> "DAYTIME"
    SkyPhase.Evening -> "EVENING"
    SkyPhase.Night -> "NIGHT"
}

fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    in 18..22 -> "Good evening"
    else -> "Hey, it's late"
}
