package com.l1tjais.stratas.ui.people

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Circle
import com.l1tjais.stratas.people.Cost
import com.l1tjais.stratas.people.Event
import com.l1tjais.stratas.people.EventKind
import com.l1tjais.stratas.people.FreeTime
import com.l1tjais.stratas.people.NoteKind
import com.l1tjais.stratas.people.PeoplePart
import com.l1tjais.stratas.people.Person
import com.l1tjais.stratas.people.Reach
import com.l1tjais.stratas.people.ReachKind
import com.l1tjais.stratas.people.Way
import com.l1tjais.stratas.people.everyWords
import com.l1tjais.stratas.people.ideasFor
import com.l1tjais.stratas.people.lastWords
import com.l1tjais.stratas.people.names
import com.l1tjais.stratas.people.peopleHidden
import com.l1tjais.stratas.people.since
import com.l1tjais.stratas.people.today
import com.l1tjais.stratas.people.togetherFor
import com.l1tjais.stratas.people.upcoming
import com.l1tjais.stratas.people.whenWords
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.LocalTint
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.SkyPage
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * People: one clear suggestion on top (who to reach out to today, and an easy way to do it),
 * then your partner and ideas for time together, birthdays and plans coming up, and everyone in
 * your circle. Made to end in a call or a coffee, not in more time on the phone.
 */
@Composable
fun PeoplePage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val circle = rememberCircle()
    @Suppress("UNUSED_EXPRESSION") env.minute
    val people = circle.all()
    val partner = circle.partner()
    fun shown(p: PeoplePart) = !board.peopleHidden(p)
    SkyPage(
        board, phase, if (people.isEmpty()) null else "${people.size} ${if (people.size == 1) "person" else "people"} who matter", "People",
        action = { tint -> IconButton({ env.openPeople(PeopleSheet.Settings) }) { Icon(Icons.Outlined.Tune, "People settings", tint = tint) } },
    ) {
        if (people.isEmpty()) EmptyCircle()
        else {
            if (shown(PeoplePart.Reach)) ReachCard()
            if (partner != null && shown(PeoplePart.Partner)) PartnerCard(partner)
            if (shown(PeoplePart.Coming)) ComingCard()
            if (partner == null && shown(PeoplePart.Ideas)) IdeasCard()
            if (shown(PeoplePart.List)) CircleCard()
        }
        Text(
            "Everything about the people in your life stays on this phone. Stratas never reads your contacts, calls or messages.",
            style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 8.dp, end = 8.dp),
        )
    }
}

@Composable
private fun EmptyCircle() {
    val env = LocalEnv.current
    StratasCard {
        SectionLabel("Your people", Icons.Outlined.People, Tint.Rose.color)
        Spacer(Modifier.height(10.dp))
        Text("Who matters most to you?", style = MaterialTheme.typography.titleLarge, color = Stratas.colors.text)
        Spacer(Modifier.height(6.dp))
        Small("Add a few people: a partner, family, close friends. Stratas remembers their birthdays, tells you when it's been a while, and gives you easy ideas for time together.", 6)
        Spacer(Modifier.height(14.dp))
        AccentButton("Add someone", { env.openPeople(PeopleSheet.Add) })
    }
}

// ---------- Who to reach out to ----------

/** The one suggestion for today, with the easiest way to act on it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReachCard() {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val context = LocalContext.current
    val c = Stratas.colors
    val today = env.days.today()
    val reach = circle.today(today, LocalTime.now())
    val rose = Tint.Rose.color
    StratasCard {
        SectionLabel(
            when (reach?.kind) { ReachKind.Birthday -> "Birthday today"; ReachKind.Date -> "A special day"; ReachKind.Ask -> "Quick question"; else -> "Reach out today" },
            Icons.Outlined.WavingHand, rose,
        )
        Spacer(Modifier.height(12.dp))
        if (reach == null) {
            val touched = circle.all().filter { it.touchedOn(today) }
            val skipped = circle.all().any { it.skipped == today }
            Text(
                when {
                    touched.isNotEmpty() -> "In touch with ${names(touched.map { it.name })} today"
                    skipped -> "Okay, not today"
                    else -> "Nobody's waiting on you"
                },
                style = MaterialTheme.typography.titleLarge, color = c.text,
            )
            Spacer(Modifier.height(6.dp))
            Small(
                if (skipped && touched.isEmpty()) "Stratas will suggest someone again tomorrow."
                else nextDueWords(circle.all(), today) ?: "Set how often you'd like to be in touch with someone, and Stratas will say when it's been a while.",
                4,
            )
            return@StratasCard
        }
        val p = reach.person
        Row(verticalAlignment = Alignment.CenterVertically) {
            Initial(p, 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(reach.event?.title ?: p.name, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(p.relation?.label, p.lastWords(today)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.subtext)
            }
        }
        Spacer(Modifier.height(10.dp))
        Small(reach.line, 4)
        reach.ask?.let { n ->
            Spacer(Modifier.height(10.dp))
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(c.chip).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("Ask about: ${n.text}", style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
        }
        Spacer(Modifier.height(14.dp))
        when (reach.kind) {
            ReachKind.Ask -> CompositionLocalProvider(LocalTint provides rose) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("This week" to 3, "This month" to 14, "Longer ago" to 60, "Not sure" to null).forEach { (l, ago) ->
                        MiniPill(l, { circle.setLastGuess(p.id, ago, today) }, filled = false)
                    }
                }
            }
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ReachButtons(reach, today, onPlan = { env.openPeople(PeopleSheet.Plan(p.id)) }) { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
            }
        }
    }
}

/** The buttons for a suggestion, shared by the People page and Today's main card. */
@Composable
fun ReachButtons(reach: Reach, today: LocalDate, onPlan: () -> Unit, primary: @Composable (String, () -> Unit) -> Unit = { t, f -> AccentButton(t, f) }, secondary: @Composable (String, () -> Unit) -> Unit = { t, f -> SoftButton(t, f) }, toast: (String) -> Unit) {
    val circle = rememberCircle()
    val context = LocalContext.current
    val p = reach.person
    val phone = p.phone
    when (reach.kind) {
        ReachKind.Birthday -> {
            if (phone != null) primary("Call") { dial(context, phone) }
            val e = reach.event
            (if (phone != null) secondary else primary)("Wished them") {
                if (e != null) circle.markDone(e.key, p.id, Way.Birthday, today, true)
                toast("Lovely. Saved.")
            }
        }
        ReachKind.Date -> {
            primary("Plan something", onPlan)
            secondary("Celebrated") { reach.event?.let { circle.markDone(it.key, p.id, Way.Together, today, true) }; toast("Lovely. Saved.") }
        }
        else -> {
            val talked = { circle.logTouch(p.id, reach.way, today); toast("Nice. Saved for ${p.name}.") }
            if (phone != null && reach.way == Way.Call) primary("Call") { dial(context, phone) }
            else if (phone != null && reach.way == Way.Message) primary("Message") { sendMessage(context, phone) }
            else if (reach.way == Way.Together || reach.way == Way.Met) primary("Plan it", onPlan)
            else if (phone != null) primary("Call") { dial(context, phone) }
            // Without their number, saying you talked is the main thing to do here.
            if (phone == null && reach.way != Way.Together && reach.way != Way.Met) primary("We talked", talked) else secondary("We talked", talked)
            secondary("Not today") { circle.update(p.id) { it.copy(skipped = today) } }
        }
    }
}

/** "Next: Ana in about 4 days." Never a score, just when. */
private fun nextDueWords(people: List<Person>, today: LocalDate): String? {
    val next = people.filter { !it.paused && it.every != null && it.lastTouch != null }
        .minByOrNull { (it.every!! - (it.daysSince(today) ?: 0)) } ?: return null
    val left = next.every!! - (next.daysSince(today) ?: 0)
    return if (left <= 0) null else "Next, Stratas will suggest ${next.name}, in about $left ${if (left == 1L) "day" else "days"}."
}

// ---------- You and your partner ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartnerCard(p: Person) {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val c = Stratas.colors
    val today = env.days.today()
    val rose = Tint.Rose.color
    StratasCard(Modifier.clickable { env.openPeople(PeopleSheet.Show(p.id)) }) {
        SectionLabel("You and ${p.name}", Icons.Outlined.FavoriteBorder, rose)
        Spacer(Modifier.height(12.dp))
        val since = p.since()
        val together = since?.let { togetherFor(it, today) }
        Text(together?.let { "Together $it" } ?: p.name, style = MaterialTheme.typography.headlineSmall, color = c.text)
        val next = upcoming(listOf(p), circle.plans().filter { p.id in it.people }, today, 366).firstOrNull()
        Spacer(Modifier.height(4.dp))
        Small(
            next?.let { e -> if (e.kind == EventKind.Plan) "Next: ${e.plan?.text ?: e.title}, ${whenWords(today, e.date)}" else "${e.title.substringBefore(" · ")} ${whenWords(today, e.date)}" }
                ?: if (since == null) "Add the day you got together, and Stratas keeps your anniversary." else "",
            3,
        )
        Spacer(Modifier.height(14.dp))
        TimeTogether(p, today)
    }
}

/** An idea for time together that fits the season, the time you have and what's safe to spend. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeTogether(p: Person, today: LocalDate) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val a = env.answers
    var time by rememberSaveable { mutableStateOf<String?>(null) }
    var cost by rememberSaveable { mutableStateOf<String?>(null) }
    var shift by rememberSaveable { mutableIntStateOf(0) }
    // When money is tight today, free ideas come first.
    val safe = if (a.hasArea(Area.Money)) com.l1tjais.stratas.ui.money.rememberSafe().second else null
    val tight = safe != null && (safe.leftToday <= 0.0 || safe.usedUp)
    val span = FreeTime.entries.firstOrNull { it.label == time }
    val chosenCost = Cost.entries.firstOrNull { it.label == cost } ?: if (tight) Cost.Free else null
    val idea = ideasFor(today, p.isPartner, span, chosenCost, shift).firstOrNull()
    SectionLabel("Something to do together", Icons.Outlined.Lightbulb)
    Spacer(Modifier.height(10.dp))
    OnePill(FreeTime.entries.map { it.label }, time) { time = it; shift = 0 }
    Spacer(Modifier.height(8.dp))
    OnePill(Cost.entries.map { it.label }, cost ?: if (tight) Cost.Free.label else null) { cost = it; shift = 0 }
    if (tight && cost == null) {
        Spacer(Modifier.height(6.dp))
        Text("Free ideas first, since today's money is used up.", style = MaterialTheme.typography.bodySmall, color = c.subtext)
    }
    Spacer(Modifier.height(14.dp))
    if (idea != null) {
        Text(idea.text, style = MaterialTheme.typography.titleMedium, color = c.text)
        Text("${idea.span.label} · ${idea.cost.label.lowercase().replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.bodySmall, color = c.subtext)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Plan it", { env.openPeople(PeopleSheet.Plan(p.id, idea.text)) })
            SoftButton("Another idea", { shift++ })
        }
    }
}

/** Without a partner: ideas for time with anyone in your circle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdeasCard() {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val today = env.days.today()
    val people = circle.all().filter { !it.paused }
    if (people.isEmpty()) return
    var who by rememberSaveable { mutableStateOf<String?>(null) }
    val p = people.firstOrNull { it.id == who } ?: circle.today(today)?.person ?: people.first()
    StratasCard {
        SectionLabel("Time together", Icons.Outlined.People, Tint.Rose.color)
        Spacer(Modifier.height(10.dp))
        if (people.size > 1) {
            OnePill(people.take(8).map { it.name }, p.name) { n -> who = people.firstOrNull { it.name == n }?.id }
            Spacer(Modifier.height(12.dp))
        }
        TimeTogether(p, today)
    }
}

// ---------- Coming up ----------

@Composable
private fun ComingCard() {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val c = Stratas.colors
    val today = env.days.today()
    val events = upcoming(circle.all(), circle.plans(), today, 60)
    StratasCard {
        SectionLabel("Coming up", Icons.Outlined.Event, Tint.Rose.color)
        Spacer(Modifier.height(10.dp))
        if (events.isEmpty()) {
            Small("No birthdays or plans in the next two months. Add birthdays to the people you care about, or plan something together.", 4)
            Spacer(Modifier.height(12.dp))
            SoftButton("Plan something", { env.openPeople(PeopleSheet.Plan()) })
            return@StratasCard
        }
        events.take(6).forEach { e -> EventRow(e, today) }
        if (events.size > 6) Small("And ${events.size - 6} more in the next two months.", 2)
        Spacer(Modifier.height(10.dp))
        SoftButton("Plan something", { env.openPeople(PeopleSheet.Plan()) })
    }
}

@Composable
private fun EventRow(e: Event, today: LocalDate) {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val c = Stratas.colors
    val icon: ImageVector = when (e.kind) { EventKind.Birthday -> Icons.Outlined.Cake; EventKind.Date -> Icons.Outlined.FavoriteBorder; EventKind.Plan -> Icons.Outlined.Event }
    val gift = if (e.kind == EventKind.Birthday) e.person?.notes(NoteKind.Gift)?.firstOrNull()?.text else null
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .clickable { e.person?.let { env.openPeople(PeopleSheet.Show(it.id)) } }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Tint.Rose.color, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    whenWords(today, e.date).replaceFirstChar { it.uppercase() } + (if (e.inDays(today) >= 7) " · " + e.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) else ""),
                    e.plan?.time?.toString()?.take(5),
                    gift?.let { "gift idea: $it" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 2,
            )
        }
        e.plan?.let { t ->
            IconButton({ circle.setPlanDone(t.id, true) }) { Icon(Icons.Outlined.RadioButtonUnchecked, "Done", tint = c.subtext) }
        }
    }
}

// ---------- Your people ----------

@Composable
private fun CircleCard() {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val c = Stratas.colors
    val today = env.days.today()
    // Your partner first, then everyone in your order; paused people at the end, quietly.
    val people = circle.all().sortedWith(compareBy({ it.paused }, { !it.isPartner }))
    StratasCard {
        SectionLabel("Your people", Icons.Outlined.People, Tint.Rose.color)
        Spacer(Modifier.height(6.dp))
        people.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { env.openPeople(PeopleSheet.Show(p.id)) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Initial(p)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall, color = if (p.paused) c.subtext else c.text)
                    Text(
                        if (p.paused) "Paused" else listOfNotNull(p.relation?.label, p.lastWords(today)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (p.touchedOn(today)) Icon(Icons.Outlined.CheckCircle, "In touch today", tint = Tint.Rose.color, modifier = Modifier.size(20.dp))
                else if (p.birthday != null) Icon(Icons.Outlined.Cake, null, tint = c.subtext, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Add someone", { env.openPeople(PeopleSheet.Add) })
            SoftButton("We talked", { env.openPeople(PeopleSheet.Log()) })
        }
    }
}

