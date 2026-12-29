package com.l1tjais.stratas.ui.setup

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.Insights
import com.l1tjais.stratas.learn.UsageInsights
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.duration
import com.l1tjais.stratas.ui.hourName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** The parts of life Stratas can cover. Anything not chosen stays out of sight. */
enum class Area(val title: String, val line: String, val icon: ImageVector) {
    Money("Money", "Spending, saving, payday", Icons.Outlined.AccountBalanceWallet),
    Health("Health & body", "Weight, sleep, food, moving", Icons.Outlined.FavoriteBorder),
    People("People", "The ones who matter", Icons.Outlined.People),
    Habits("Habits", "Build good ones, drop the rest", Icons.Outlined.Repeat),
    Plans("Plans & goals", "Days, weeks, big things", Icons.Outlined.EventNote),
    Mind("Mind & mood", "Stress, calm, how you feel", Icons.Outlined.SelfImprovement),
}

fun Answers.hasArea(a: Area) = has(Q.AREAS, a.name)

class Chapter(val id: String, val title: String, val intro: String, val content: @Composable (Answers) -> Unit)

/** The chapters of setup, in order. Chapters for parts of life you didn't pick are left out. */
fun chapters(a: Answers): List<Chapter> = buildList {
    add(Chapter("you", "First, you", "The basics, so Stratas can talk to you like a person.") { YouChapter(it) })
    add(Chapter("day", "Your day", "When it starts, when it ends, and what fills it.") { DayChapter(it) })
    add(Chapter("areas", "Your life", "Pick the parts of life Stratas should help with. You can change this any time.") { AreasChapter(it) })
    if (a.hasArea(Area.Money)) add(Chapter("money", "Money", "A few numbers so Stratas can keep an eye on it for you.") { MoneyChapter(it) })
    if (a.hasArea(Area.Health)) add(Chapter("health", "Health & body", "Where you are now and where you'd like to be.") { HealthChapter(it) })
    if (a.hasArea(Area.People)) add(Chapter("people", "People", "The people you never want to forget about.") { PeopleChapter(it) })
    if (a.hasArea(Area.Habits) || a.hasArea(Area.Mind) || a.hasArea(Area.Plans)) {
        add(Chapter("habits", "Habits & mind", "What you'd like to do more of, and less of.") { HabitsChapter(it) })
    }
    add(Chapter("phone", "You and your phone", "No judging. Knowing your patterns is how they change.") { PhoneChapter(it) })
    add(Chapter("learn", "Let Stratas learn", "Stratas can notice your habits on its own, so you don't have to track anything.") { LearnChapter(it) })
    add(Chapter("goal", "Your 3 months", "One clear picture of where you're heading.") { GoalChapter(it) })
    add(Chapter("look", "Make it yours", "Pick how Stratas looks. More choices come later.") { LookChapter(it) })
    add(Chapter("done", "All set", "") { DoneChapter(it) })
}

private val metricByDefault get() = Locale.getDefault().country !in setOf("US", "LR", "MM")
fun Answers.metric() = (this[Q.UNITS] ?: if (metricByDefault) "metric" else "imperial") == "metric"

@Composable
private fun YouChapter(a: Answers) {
    Question("What should Stratas call you?") { TextAnswer(a[Q.NAME], { a[Q.NAME] = it.trim() }, "Your name or nickname") }
    Question("When's your birthday?", "Optional. Stratas will make that day a little special.") {
        DateAnswer(a[Q.BIRTHDAY], "Choose a date") { a[Q.BIRTHDAY] = it }
    }
    Question("Kilos or pounds?") {
        OnePill(listOf("Kilos and centimeters", "Pounds and feet"), if (a.metric()) "Kilos and centimeters" else "Pounds and feet") {
            if (it != null) a[Q.UNITS] = if (it.startsWith("Kilos")) "metric" else "imperial"
        }
    }
}

@Composable
private fun DayChapter(a: Answers) {
    Question("When do you usually wake up and go to sleep?", "Stratas uses this to know your mornings and evenings, and to notice late-night scrolling.") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeAnswer("Wake up", a[Q.WAKE], "07:00", { a[Q.WAKE] = it }, Modifier.weight(1f))
            TimeAnswer("Sleep", a[Q.SLEEP], "23:00", { a[Q.SLEEP] = it }, Modifier.weight(1f))
        }
    }
    Question("What fills most of your days?") {
        OnePill(listOf("Work", "School or uni", "Both", "Looking for work", "Taking time off", "Something else"), a[Q.OCCUPATION]) { a[Q.OCCUPATION] = it }
    }
    val busy = a[Q.OCCUPATION] in setOf("Work", "School or uni", "Both")
    if (busy) {
        Question("Which days, and what hours?") {
            Pills(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), { a.has(Q.WORK_DAYS, it) }) { a.toggle(Q.WORK_DAYS, it) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeAnswer("Starts", a[Q.WORK_START], "09:00", { a[Q.WORK_START] = it }, Modifier.weight(1f))
                TimeAnswer("Ends", a[Q.WORK_END], "17:00", { a[Q.WORK_END] = it }, Modifier.weight(1f))
            }
        }
    }
    Question("When do you feel the most awake and sharp?", "Stratas will save the important things for then.") {
        OnePill(listOf("Morning", "Midday", "Afternoon", "Evening", "Late night"), a[Q.ENERGY]) { a[Q.ENERGY] = it }
    }
}

@Composable
private fun AreasChapter(a: Answers) {
    Area.entries.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { area ->
                AreaTile(area.icon, area.title, area.line, a.hasArea(area), Modifier.weight(1f)) { a.toggle(Q.AREAS, area.name) }
            }
        }
    }
    Text(
        "Screen time is always part of Stratas. Each part you pick adds a few questions next.",
        style = MaterialTheme.typography.bodySmall,
        color = Stratas.colors.subtext,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

@Composable
private fun MoneyChapter(a: Answers) {
    val currencies = listOf("€", "$", "£", "lei", "CHF", "zł", "kr")
    Question("Which currency?") {
        OnePill(currencies, a[Q.CURRENCY]?.takeIf { it in currencies }) { a[Q.CURRENCY] = it }
        Spacer(Modifier.height(10.dp))
        TextAnswer(a[Q.CURRENCY]?.takeIf { it !in currencies }, { a[Q.CURRENCY] = it.trim() }, "Or type another")
    }
    val cur = a[Q.CURRENCY] ?: ""
    Question("How does money come in?") {
        OnePill(listOf("Once a month", "Every two weeks", "Every week", "It varies", "No regular pay"), a[Q.PAY_RHYTHM]) { a[Q.PAY_RHYTHM] = it }
        if (a[Q.PAY_RHYTHM] == "Once a month") {
            Spacer(Modifier.height(12.dp))
            TextAnswer(a[Q.PAYDAY], { a[Q.PAYDAY] = it }, "Payday, day of the month (like 15)", number = true)
        }
    }
    Question("How much do you want to spend in a month?", "Everything except savings. A rough number is fine.") {
        TextAnswer(a[Q.MONTHLY_BUDGET], { a[Q.MONTHLY_BUDGET] = it }, "Monthly spending", number = true, suffix = cur)
    }
    Question("And put aside each month?") {
        TextAnswer(a[Q.SAVE_GOAL], { a[Q.SAVE_GOAL] = it }, "Monthly saving", number = true, suffix = cur)
    }
    Question("What would help most with money?", "Pick as many as you like.") {
        Pills(
            listOf("Know where it goes", "Fewer impulse buys", "Save for something", "Pay off debt", "A safety cushion", "Earn more", "Stick to a budget"),
            { a.has(Q.MONEY_WISHES, it) },
        ) { a.toggle(Q.MONEY_WISHES, it) }
    }
}

@Composable
private fun HealthChapter(a: Answers) {
    val metric = a.metric()
    Question("Your height and weight", "Only you see this. It's the starting line for your progress.") {
        if (metric) {
            TextAnswer(a[Q.HEIGHT]?.let { "%.0f".format(it.toFloat()) }, { a[Q.HEIGHT] = it }, "Height", number = true, suffix = "cm")
        } else {
            val cm = a.float(Q.HEIGHT)
            val totalIn = cm?.let { Math.round(it / 2.54f) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                var ft by remember { mutableStateOf(totalIn?.div(12)?.toString() ?: "") }
                var inch by remember { mutableStateOf(totalIn?.rem(12)?.toString() ?: "") }
                fun save() {
                    val f = ft.toFloatOrNull() ?: return
                    a.setNumber(Q.HEIGHT, (f * 12 + (inch.toFloatOrNull() ?: 0f)) * 2.54f)
                }
                TextAnswer(ft, { ft = it; save() }, "Feet", Modifier.weight(1f), number = true, suffix = "ft")
                TextAnswer(inch, { inch = it; save() }, "Inches", Modifier.weight(1f), number = true, suffix = "in")
            }
        }
        Spacer(Modifier.height(10.dp))
        WeightAnswer(a, Q.WEIGHT, "Weight now", metric)
        Spacer(Modifier.height(10.dp))
        WeightAnswer(a, Q.GOAL_WEIGHT, "Goal weight (optional)", metric)
    }
    Question("What matters most for your body right now?") {
        Pills(
            listOf("Lose weight", "Build muscle", "Sleep better", "Eat better", "Move more", "Drink more water", "Less stress", "More energy"),
            { a.has(Q.HEALTH_FOCUS, it) },
        ) { a.toggle(Q.HEALTH_FOCUS, it) }
    }
    Question("How active are your days?") {
        OnePill(listOf("Mostly sitting", "A bit active", "Active", "Very active"), a[Q.ACTIVITY]) { a[Q.ACTIVITY] = it }
    }
    Question("How much sleep do you want each night?") {
        AmountSlider(a.float(Q.SLEEP_GOAL) ?: 8f, 5f..10f, 9, { "%s hours".format(it.toString().removeSuffix(".0")) }) { a.setNumber(Q.SLEEP_GOAL, Math.round(it * 2) / 2f) }
    }
    Question("A daily steps goal?") {
        OnePill(listOf("5,000", "7,500", "10,000", "12,000", "No steps goal"), a[Q.STEPS_GOAL]) { a[Q.STEPS_GOAL] = it }
    }
    Question("Glasses of water a day?") {
        AmountSlider((a.int(Q.WATER_GOAL) ?: 8).toFloat(), 4f..12f, 7, { "${it.toInt()} glasses" }) { a.setNumber(Q.WATER_GOAL, it.toInt()) }
    }
}

@Composable
private fun WeightAnswer(a: Answers, key: String, label: String, metric: Boolean) {
    val kg = a.float(key)
    val shown = kg?.let { if (metric) "%.1f".format(Locale.US, it) else "%.1f".format(Locale.US, it * 2.20462f) }?.removeSuffix(".0")
    TextAnswer(shown, { t ->
        val v = t.toFloatOrNull()
        a.setNumber(key, v?.let { if (metric) it else it / 2.20462f })
    }, label, number = true, suffix = if (metric) "kg" else "lb")
}

@Composable
private fun PeopleChapter(a: Answers) {
    val c = Stratas.colors
    val people = a.records(Q.PEOPLE)
    Question("Who matters most to you?", "Partner, family, friends. Add as many as you like.") {
        people.forEachIndexed { i, p ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(c.chip).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text(p["name"] ?: "", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text(listOfNotNull(p["relation"], p["birthday"]?.let { "birthday $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.subtext)
                }
                IconButton({ a.setRecords(Q.PEOPLE, people.filterIndexed { j, _ -> j != i }) }) { Icon(Icons.Outlined.Close, "Remove", tint = c.subtext) }
            }
        }
        var key by remember { mutableIntStateOf(0) }
        var name by remember { mutableStateOf("") }
        var relation by remember { mutableStateOf<String?>(null) }
        var birthday by remember { mutableStateOf<String?>(null) }
        androidx.compose.runtime.key(key) {
            TextAnswer("", { name = it }, "Name")
            Spacer(Modifier.height(10.dp))
            OnePill(listOf("Partner", "Family", "Friend", "Work", "Other"), relation) { relation = it }
            Spacer(Modifier.height(10.dp))
            DateAnswer(birthday, "Their birthday (optional)") { birthday = it }
        }
        Spacer(Modifier.height(12.dp))
        SoftButton(if (people.isEmpty()) "Add person" else "Add another", {
            if (name.isNotBlank()) {
                a.setRecords(Q.PEOPLE, people + buildMap {
                    put("name", name.trim())
                    relation?.let { put("relation", it) }
                    birthday?.let { put("birthday", it) }
                })
                name = ""; relation = null; birthday = null; key++
            }
        })
    }
    Question("What would you like to be better at?") {
        Pills(
            listOf("Remember birthdays", "Keep in touch", "Plan time together", "Remember what matters to them", "Be present, not on my phone"),
            { a.has(Q.PEOPLE_WISH, it) },
        ) { a.toggle(Q.PEOPLE_WISH, it) }
    }
}

@Composable
private fun CustomPills(a: Answers, key: String, options: List<String>, placeholder: String) {
    val extra = a.list(key).filter { it !in options }
    Pills(options + extra, { a.has(key, it) }) { a.toggle(key, it) }
    Spacer(Modifier.height(10.dp))
    var k by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.runtime.key(k) { TextAnswer("", { text = it }, placeholder, Modifier.weight(1f)) }
        SoftButton("Add", { if (text.isNotBlank()) { a.setList(key, a.list(key) + text.trim()); text = ""; k++ } })
    }
}

@Composable
private fun HabitsChapter(a: Answers) {
    if (a.hasArea(Area.Habits)) {
        Question("Habits you want to build") {
            CustomPills(a, Q.HABITS_BUILD, listOf("Exercise", "Read", "Walk", "Meditate", "Journal", "Wake up early", "Cook at home", "Stretch", "Learn something", "Tidy up"), "Something else")
        }
        Question("Habits you want to drop") {
            CustomPills(a, Q.HABITS_BREAK, listOf("Scrolling in bed", "Late nights", "Junk food", "Impulse buying", "Too much gaming", "Smoking or vaping", "Skipping meals", "Putting things off"), "Something else")
        }
    }
    if (a.hasArea(Area.Mind)) {
        Question("How would you like to feel more often?") {
            Pills(listOf("Calm", "Less stressed", "Less anxious", "Happier", "More present", "More confident", "Rested"), { a.has(Q.MIND, it) }) { a.toggle(Q.MIND, it) }
        }
    }
    if (a.hasArea(Area.Plans)) {
        Question("How do you like to plan?") {
            OnePill(listOf("Day by day", "A week ahead", "Big goals, small steps", "I don't plan (yet)"), a[Q.PLANS]) { a[Q.PLANS] = it }
        }
    }
}

@Composable
private fun PhoneChapter(a: Answers) {
    Question("What pulls you in the most?") {
        Pills(
            listOf("Social media", "Short videos", "Games", "YouTube", "Messaging", "Shows and films", "News", "Shopping", "Just browsing"),
            { a.has(Q.PULLS, it) },
        ) { a.toggle(Q.PULLS, it) }
    }
    Question("Why do you usually pick up your phone?", "Be honest, nobody else sees this.") {
        Pills(
            listOf("Boredom", "Pure habit", "Stress", "Avoiding something", "Feeling lonely", "A notification", "Can't sleep", "To switch off", "Fear of missing out"),
            { a.has(Q.WHY, it) },
        ) { a.toggle(Q.WHY, it) }
    }
    Question("When is it worst?") {
        Pills(
            listOf("Right after waking", "In bed at night", "At work or school", "After work", "Evenings", "Weekends", "When I'm alone", "When I'm tired"),
            { a.has(Q.WORST_TIMES, it) },
        ) { a.toggle(Q.WORST_TIMES, it) }
    }
    Question("Roughly how much time a day on your phone now?", "Your guess. Stratas will check it against the real number later.") {
        AmountSlider(a.float(Q.SCREEN_NOW) ?: 5f, 1f..12f, 21, ::hoursText) { a.setNumber(Q.SCREEN_NOW, Math.round(it * 2) / 2f) }
    }
    Question("And where would you like it to be?") {
        AmountSlider(a.float(Q.SCREEN_GOAL) ?: 2f, 0.5f..8f, 14, ::hoursText) { a.setNumber(Q.SCREEN_GOAL, Math.round(it * 2) / 2f) }
    }
    Question("What would you rather do with that time?", "Stratas will suggest these instead of scrolling.") {
        Pills(
            listOf("Go outside", "Gym or sport", "Read", "Cook", "See friends", "Time with my partner", "Learn a skill", "Play music", "Make something", "Sleep more", "Call family", "Clean up"),
            { a.has(Q.INSTEAD, it) },
        ) { a.toggle(Q.INSTEAD, it) }
    }
    Question("How should Stratas nudge you?") {
        val styles = listOf(
            "Whisper" to "A soft hint, easy to ignore.",
            "Friendly" to "A kind reminder, like a friend would.",
            "Honest" to "Straight to the point, still kind.",
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.forEach { (name, line) ->
                ChoiceRow(name, line, a[Q.NUDGE] == name) { a[Q.NUDGE] = name }
            }
        }
    }
}

fun hoursText(h: Float): String = when {
    h < 1f -> "${(h * 60).toInt()} minutes"
    h == 1f -> "1 hour"
    h % 1f == 0f -> "${h.toInt()} hours"
    else -> "%.1f hours".format(Locale.US, h)
}

@Composable
fun ChoiceRow(title: String, line: String, selected: Boolean, onClick: () -> Unit) {
    val c = Stratas.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) c.accent.copy(alpha = 0.16f) else c.chip)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.text)
            Text(line, style = MaterialTheme.typography.bodySmall, color = c.subtext)
        }
        if (selected) Icon(Icons.Outlined.CheckCircle, null, tint = c.accent)
    }
}

@Composable
private fun LearnChapter(a: Answers) {
    val context = LocalContext.current
    val c = Stratas.colors
    var access by remember { mutableStateOf(UsageInsights.hasAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { access = UsageInsights.hasAccess(context) }

    if (!access) {
        StratasCard {
            Text("What Stratas will learn", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            Bullet(Icons.Outlined.Visibility, "When you're on your phone most, and which apps take the time")
            Bullet(Icons.Outlined.AutoAwesome, "What you open first after unlocking, how long you stay, and what ends it")
            Bullet(Icons.Outlined.Lock, "Never your messages, what you type or what you see. Nothing leaves your phone.")
            Spacer(Modifier.height(14.dp))
            Text(
                "Android will open a list. Find Stratas, turn the switch on, then come back here.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.subtext,
            )
            Spacer(Modifier.height(14.dp))
            AccentButton("Allow usage access", { UsageInsights.openAccessSettings(context) })
        }
        Text(
            "Not now? Skip, and you can turn it on later from the home screen.",
            style = MaterialTheme.typography.bodySmall,
            color = c.subtext,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        return
    }

    val data by produceState<Pair<Insights?, List<String>>?>(null, access) {
        value = withContext(Dispatchers.Default) { UsageInsights.compute(context) to UsageInsights.recentApps(context) }
    }
    StratasCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CheckCircle, null, tint = c.accent)
            Spacer(Modifier.width(10.dp))
            Text("Stratas is learning", style = MaterialTheme.typography.titleMedium, color = c.text)
        }
        Spacer(Modifier.height(12.dp))
        val ins = data?.first
        if (data == null) {
            Text("Looking at the last few days…", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
        } else if (ins == null || ins.screenPerDay < 60_000) {
            Text("Not much to see yet. Stratas will learn as the days go by.", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
        } else {
            Text("Already, from the last ${ins.days} days:", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
            Spacer(Modifier.height(8.dp))
            Fact("${duration(ins.screenPerDay)} a day on your phone" + (a.float(Q.SCREEN_NOW)?.let { " (you guessed ${hoursText(it)})" } ?: ""))
            Fact("Your busiest hour is ${hourName(ins.peakHour)}")
            Fact("You unlock it about ${ins.unlocksPerDay.toInt()} times a day")
            ins.firstAfterUnlock.firstOrNull()?.let { Fact("After unlocking, you usually open ${it.first} first") }
        }
    }

    val recent = data?.second.orEmpty()
    if (recent.isNotEmpty()) {
        LaunchedEffect(recent) {
            // First visit: start from Stratas's own guess of which apps are distracting.
            if (a[Q.DISTRACTING_APPS] == null) {
                a.setList(Q.DISTRACTING_APPS, recent.filter { UsageInsights.guessDistracting(context, it) }.ifEmpty { listOf("none") })
            }
        }
        Question("Which of these pull you in?", "Your most used apps lately. Stratas will watch these ones closely.") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recent.forEach { pkg -> AppRow(pkg, a.has(Q.DISTRACTING_APPS, pkg)) { a.toggle(Q.DISTRACTING_APPS, pkg) } }
            }
        }
    }
}

@Composable
private fun AppRow(pkg: String, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val c = Stratas.colors
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    val label = remember(pkg) { UsageInsights.label(context, pkg) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) c.accent.copy(alpha = 0.16f) else c.chip.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Image(it, null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) } ?: Spacer(Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Outlined.CheckCircle, null, tint = c.accent)
    }
}

@Composable
private fun Bullet(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 5.dp)) {
        Icon(icon, null, tint = Stratas.colors.accent, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Stratas.colors.text)
    }
}

@Composable
fun Fact(text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text("•", color = Stratas.colors.accent, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Stratas.colors.text)
    }
}

@Composable
private fun GoalChapter(a: Answers) {
    Question("In 3 months, what would you love to be different?", "Picture a normal day then. What does it look like?") {
        TextAnswer(a[Q.GOAL_3M], { a[Q.GOAL_3M] = it }, "Like: I wake up rested, I'm at the gym three times a week, and I barely open TikTok", singleLine = false)
    }
    Question("Why does that matter to you?", "On hard days, Stratas will remind you of this.") {
        TextAnswer(a[Q.GOAL_WHY], { a[Q.GOAL_WHY] = it }, "Your reason, in your words", singleLine = false)
    }
    val starts = listOf("Screen time") + Area.entries.filter { a.hasArea(it) }.map { it.title }
    Question("Where should Stratas start?", "One thing first. The rest follows.") {
        OnePill(starts, a[Q.FIRST_FOCUS]) { a[Q.FIRST_FOCUS] = it }
    }
}

@Composable
private fun LookChapter(a: Answers) {
    Question("Dark or light?") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val current = a[Q.THEME] ?: "phone"
            ChoiceRow("Follow my phone", "Dusk when your phone is dark, Daybreak when it's light.", current == "phone") { a[Q.THEME] = "phone" }
            ChoiceRow("Dusk", "Soft, warm dark. Easy on the eyes at night.", current == "dark") { a[Q.THEME] = "dark" }
            ChoiceRow("Daybreak", "Cream, peach and gold.", current == "light") { a[Q.THEME] = "light" }
        }
    }
}

@Composable
private fun DoneChapter(a: Answers) {
    val c = Stratas.colors
    StratasCard {
        Text(a.name?.let { "Nice to meet you, $it." } ?: "Nice to meet you.", style = MaterialTheme.typography.headlineSmall, color = c.text)
        Spacer(Modifier.height(8.dp))
        Text("Here's what Stratas knows so far:", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
        Spacer(Modifier.height(10.dp))
        summary(a).forEach { Fact(it) }
    }
    Text(
        "You can change any answer later from the home screen. Your Today screen comes next, built around what you picked.",
        style = MaterialTheme.typography.bodySmall,
        color = c.subtext,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

/** A short plain-words summary of the answers. */
fun summary(a: Answers): List<String> = buildList {
    if (a[Q.WAKE] != null || a[Q.SLEEP] != null) add("Your day runs from ${a[Q.WAKE] ?: "07:00"} to ${a[Q.SLEEP] ?: "23:00"}")
    a[Q.OCCUPATION]?.let { occ ->
        val days = a.list(Q.WORK_DAYS)
        add(if (days.isNotEmpty()) "$occ on ${days.joinToString(", ")}" else occ)
    }
    val areas = Area.entries.filter { a.hasArea(it) }.map { it.title.lowercase() }
    if (areas.isNotEmpty()) add("Helping with screen time, " + areas.joinToString(", "))
    a.float(Q.WEIGHT)?.let { w ->
        val goal = a.float(Q.GOAL_WEIGHT)
        val unit = if (a.metric()) "kg" else "lb"
        fun f(v: Float) = "%.0f".format(if (a.metric()) v else v * 2.20462f)
        add(if (goal != null) "From ${f(w)} $unit toward ${f(goal)} $unit" else "Starting at ${f(w)} $unit")
    }
    a.records(Q.PEOPLE).takeIf { it.isNotEmpty() }?.let { p -> add("Keeping ${p.joinToString(", ") { it["name"] ?: "" }} close") }
    a.list(Q.HABITS_BUILD).takeIf { it.isNotEmpty() }?.let { add("Building: ${it.joinToString(", ").lowercase()}") }
    a.list(Q.HABITS_BREAK).takeIf { it.isNotEmpty() }?.let { add("Dropping: ${it.joinToString(", ").lowercase()}") }
    val now = a.float(Q.SCREEN_NOW)
    val goal = a.float(Q.SCREEN_GOAL)
    if (now != null && goal != null) add("Phone time from about ${hoursText(now)} down to ${hoursText(goal)}")
    a.list(Q.INSTEAD).takeIf { it.isNotEmpty() }?.let { add("Instead of scrolling: ${it.take(3).joinToString(", ").lowercase()}") }
    a[Q.FIRST_FOCUS]?.let { add("Starting with ${it.lowercase()}") }
    if (isEmpty()) add("Not much yet, and that's fine. Stratas learns as you go.")
}
