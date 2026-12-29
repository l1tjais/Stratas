package com.l1tjais.stratas.ui.home

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.DirectionsRun
import com.l1tjais.stratas.health.healthHidden
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.AppJournal
import com.l1tjais.stratas.learn.UsageInsights
import com.l1tjais.stratas.ui.InsightsBody
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.rememberSkyPhase
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.hasArea
import com.l1tjais.stratas.ui.setup.metric
import com.l1tjais.stratas.update.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** What the main screen needs from the app around it. */
class ShellActions(
    val onCheckForUpdates: () -> Unit,
    val onUpdate: () -> Unit,
    val onAllowInstalls: () -> Unit,
    val onShowWhatsNew: () -> Unit,
    val onEditAnswers: () -> Unit,
)

/** The app after setup: the tab you're on, the bar of tabs at the bottom, and the plus button. */
@Composable
fun MainShell(updateState: UpdateState, actions: ShellActions, phase: SkyPhase = rememberSkyPhase(), startTab: Tab = Tab.Today) {
    val context = LocalContext.current
    val answers = remember { Answers.get(context) }
    val board = remember { Board.get(context) }
    val days = remember { Days.get(context) }
    var access by remember { mutableStateOf(UsageInsights.hasAccess(context)) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { access = UsageInsights.hasAccess(context); refresh++ }
    // A minute tick, so what's "now" (the main card, your day, bedtime, a new day at midnight)
    // stays right while Stratas is open.
    val minute by produceState(0) {
        while (true) {
            kotlinx.coroutines.delay(60_000 - System.currentTimeMillis() % 60_000 + 200)
            value++
        }
    }
    // First: still looking. Second: what was found, if anything.
    val usage by produceState(false to (null as com.l1tjais.stratas.learn.Insights?), access, refresh) {
        value = true to if (access) withContext(Dispatchers.Default) { runCatching { UsageInsights.compute(context) }.getOrNull() } else null
    }

    androidx.compose.runtime.LaunchedEffect(Unit) { board.offerDayCard(answers); board.offerDayTab(answers) }
    // Today's one thing and goal steps tick each other off, wherever either was changed.
    val goals = remember { com.l1tjais.stratas.data.Goals.get(context) }
    androidx.compose.runtime.LaunchedEffect(days.text(Days.ONE), days.text(Days.ONE_DONE), refresh) { com.l1tjais.stratas.ui.progress.syncOneThing(goals, days) }

    val tabs = board.tabs(answers)
    var tabName by rememberSaveable { mutableStateOf(startTab.name) }
    val tab = tabs.firstOrNull { it.name == tabName } ?: Tab.Today
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var dayOpen by rememberSaveable { mutableStateOf(false) }
    var moneyOpen by rememberSaveable { mutableStateOf(false) }
    var moneySheet by remember { mutableStateOf<com.l1tjais.stratas.ui.money.MoneySheet?>(null) }
    var healthOpen by rememberSaveable { mutableStateOf(false) }
    var healthSheet by remember { mutableStateOf<com.l1tjais.stratas.ui.health.HealthSheet?>(null) }
    var peopleOpen by rememberSaveable { mutableStateOf(false) }
    var peopleSheet by remember { mutableStateOf<com.l1tjais.stratas.ui.people.PeopleSheet?>(null) }
    // Habits, Plans and Your week open over the current tab when they aren't one of your tabs.
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }
    var habitSheet by remember { mutableStateOf<com.l1tjais.stratas.ui.habits.HabitSheet?>(null) }
    var planSheet by remember { mutableStateOf<com.l1tjais.stratas.ui.plans.PlanSheet?>(null) }
    // Habits picked in setup join the habit list (and leave it when unpicked there).
    val habits = remember { com.l1tjais.stratas.data.Habits.get(context) }
    val plans = remember { com.l1tjais.stratas.data.Plans.get(context) }
    androidx.compose.runtime.LaunchedEffect(answers[Q.HABITS_BUILD]) { habits.syncFromSetup() }
    // A plan that's a goal step stays ticked in step with the goal.
    androidx.compose.runtime.LaunchedEffect(goals[com.l1tjais.stratas.data.Goals.ALL], refresh) { plans.syncGoals() }
    // Steps, sleep, weight and workouts from Samsung Health, each time Stratas comes back to the front.
    androidx.compose.runtime.LaunchedEffect(refresh) {
        if (answers.hasArea(Area.Health)) {
            runCatching { com.l1tjais.stratas.health.HealthLink.sync(context, days, board) }
            com.l1tjais.stratas.health.autoTickHabits(answers, days)
        }
    }
    // A payday moved in the middle of a month: the money from the last real payday still counts until the new one.
    val money = remember { com.l1tjais.stratas.data.Money.get(context) }
    androidx.compose.runtime.LaunchedEffect(answers[Q.PAY_RHYTHM], answers[Q.PAYDAY], answers[Q.PAY_ANCHOR]) {
        // Waits until a slider settles, so only the final payday counts as the change.
        kotlinx.coroutines.delay(2500)
        money.noticePlanChange(answers, days.today())
    }
    androidx.compose.runtime.LaunchedEffect(tab) { AppJournal.onScreen(tab.label) }
    BackHandler(enabled = tab != Tab.Today || editing || dayOpen || moneyOpen || healthOpen || peopleOpen || overlay != null) {
        when {
            overlay != null -> overlay = null
            dayOpen -> dayOpen = false
            moneyOpen -> moneyOpen = false
            healthOpen -> healthOpen = false
            peopleOpen -> peopleOpen = false
            editing -> editing = false
            else -> tabName = Tab.Today.name
        }
    }

    val env = Env(
        answers = answers,
        board = board,
        days = days,
        access = access,
        insights = usage.second,
        loaded = usage.first,
        onEditAnswers = actions.onEditAnswers,
        onAllowUsage = { UsageInsights.openAccessSettings(context) },
        openTab = { t ->
            // "Your day" and Money open even when they aren't one of your tabs.
            if (t == Tab.Day && Tab.Day !in tabs) dayOpen = true
            else if (t == Tab.Money && Tab.Money !in tabs) moneyOpen = true
            else if (t == Tab.Health && Tab.Health !in tabs) healthOpen = true
            else if (t == Tab.People && Tab.People !in tabs) peopleOpen = true
            else if ((t == Tab.Habits || t == Tab.Plans || t == Tab.Week) && t !in tabs) overlay = t.name
            else { tabName = t.name; overlay = null }
        },
        close = { (context as? Activity)?.moveTaskToBack(true) },
        minute = minute,
        openMoney = { moneySheet = it },
        money = money,
        openHealth = { healthSheet = it },
        openPeople = { peopleSheet = it },
        openHabits = { habitSheet = it },
        openPlans = { planSheet = it },
    )
    // Pages run all the way down behind the bar (it has rounded corners and a raised plus),
    // and leave room at their end so the last card can scroll clear of it.
    val barSpace = 66.dp + androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    CompositionLocalProvider(LocalEnv provides env, LocalBarSpace provides barSpace) {
        Box(Modifier.fillMaxSize().background(Stratas.colors.background)) {
            Box(Modifier.fillMaxSize()) {
                val over = overlay?.let { n -> Tab.entries.firstOrNull { it.name == n } }?.takeIf { it != tab }
                val shown = if (over != null) over else if (dayOpen && tab != Tab.Day) Tab.Day else if (moneyOpen && tab != Tab.Money) Tab.Money else if (healthOpen && tab != Tab.Health) Tab.Health else if (peopleOpen && tab != Tab.People) Tab.People else tab
                AnimatedContent(shown, transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) }, label = "tab") { t ->
                    when (t) {
                        Tab.Today -> TodayScreen(board, phase, editing) { editing = it }
                        Tab.Day -> DayPage(board, phase)
                        Tab.Life -> LifePage(board, phase)
                        Tab.Progress -> com.l1tjais.stratas.ui.progress.ProgressTab(board, phase) { WeekCard() }
                        Tab.You -> YouPage(board, phase, updateState, actions) { editing = true; tabName = Tab.Today.name }
                        Tab.Money -> com.l1tjais.stratas.ui.money.MoneyPage(board, phase)
                        Tab.Health -> com.l1tjais.stratas.ui.health.HealthPage(board, phase)
                        Tab.People -> com.l1tjais.stratas.ui.people.PeoplePage(board, phase)
                        Tab.Habits -> com.l1tjais.stratas.ui.habits.HabitsPage(board, phase)
                        Tab.Plans -> com.l1tjais.stratas.ui.plans.PlansPage(board, phase)
                        Tab.Week -> com.l1tjais.stratas.ui.plans.WeekPage(board, phase)
                        else -> AreaPage(t, board, phase)
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                BottomBar(tabs, tab, onTab = { tabName = it.name; overlay = null; dayOpen = false; moneyOpen = false; healthOpen = false; peopleOpen = false; if (it != Tab.Today) editing = false }, onPlus = { adding = true })
            }
        }
        if (adding) QuickAdd({ adding = false }, { adding = false; healthSheet = it }, { adding = false; peopleSheet = it }, { adding = false; planSheet = it }) { adding = false; moneySheet = it }
        moneySheet?.let { com.l1tjais.stratas.ui.money.MoneySheets(it) { s -> moneySheet = s } }
        healthSheet?.let { com.l1tjais.stratas.ui.health.HealthSheets(it, null) { s -> healthSheet = s } }
        peopleSheet?.let { com.l1tjais.stratas.ui.people.PeopleSheets(it) { s -> peopleSheet = s } }
        habitSheet?.let { com.l1tjais.stratas.ui.habits.HabitSheets(it) { s -> habitSheet = s } }
        planSheet?.let { com.l1tjais.stratas.ui.plans.PlanSheets(it) { s -> planSheet = s } }
    }
}

/** How much of the bottom of the screen the tab bar covers, so pages can leave room for it. */
val LocalBarSpace = androidx.compose.runtime.compositionLocalOf { 0.dp }

val Tab.icon: ImageVector
    get() = when (this) {
        Tab.Today -> Icons.Outlined.WbSunny
        Tab.Day -> Icons.Outlined.Schedule
        Tab.Life -> Icons.Outlined.GridView
        Tab.Progress -> Icons.Outlined.Insights
        Tab.Money -> Icons.Outlined.AccountBalanceWallet
        Tab.Health -> Icons.Outlined.FavoriteBorder
        Tab.People -> Icons.Outlined.People
        Tab.Habits -> Icons.Outlined.Repeat
        Tab.Plans -> Icons.Outlined.EventNote
        Tab.Week -> Icons.Outlined.CalendarViewWeek
        Tab.Mind -> Icons.Outlined.SelfImprovement
        Tab.You -> Icons.Outlined.Person
    }

/**
 * The tabs, with the round plus button raised above the bar.
 * Up to five tabs share the bar evenly with the plus in the middle. With more, the tabs scroll
 * sideways under a soft fade that shows there's more, and the plus waits at the end.
 */
@Composable
private fun BottomBar(tabs: List<Tab>, current: Tab, onTab: (Tab) -> Unit, onPlus: () -> Unit) {
    val c = Stratas.colors
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    Box(Modifier.fillMaxWidth()) {
        // The bar itself starts 20dp lower, so the plus can rise above it and still be tapped all over.
        Box(Modifier.matchParentSize().padding(top = 20.dp).background(c.card, shape).border(1.dp, c.line, shape))
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp)
                .height(86.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (tabs.size <= 5) {
                val left = tabs.take(tabs.size / 2)
                val right = tabs.drop(left.size)
                left.forEach { androidx.compose.runtime.key(it) { TabItem(it, it == current, Modifier.weight(1f)) { onTab(it) } } }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { PlusButton(onPlus) }
                right.forEach { androidx.compose.runtime.key(it) { TabItem(it, it == current, Modifier.weight(1f)) { onTab(it) } } }
            } else {
                ScrollingTabs(tabs, current, onTab, Modifier.weight(1f))
                Box(Modifier.width(72.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) { PlusButton(onPlus) }
            }
        }
    }
}

@Composable
private fun ScrollingTabs(tabs: List<Tab>, current: Tab, onTab: (Tab) -> Unit, modifier: Modifier) {
    val c = Stratas.colors
    val scroll = rememberScrollState()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.height(66.dp)) {
        // Four and a half tabs fit, so half a tab always peeks out at the edge: a sign there's more to swipe to.
        val itemW = (maxWidth / 4.5f).coerceAtLeast(60.dp)
        val itemPx = with(androidx.compose.ui.platform.LocalDensity.current) { itemW.toPx() }
        // Keep the tab you're on in view, for example after picking it from a card.
        androidx.compose.runtime.LaunchedEffect(current, tabs) {
            androidx.compose.runtime.snapshotFlow { scroll.viewportSize }.first { it > 0 }
            val i = tabs.indexOf(current)
            if (i >= 0) {
                val start = (i * itemPx).toInt()
                val end = start + itemPx.toInt()
                if (start < scroll.value) scroll.animateScrollTo(start)
                else if (end > scroll.value + scroll.viewportSize) scroll.animateScrollTo(end - scroll.viewportSize)
            }
        }
        Row(Modifier.fillMaxSize().horizontalScroll(scroll)) {
            tabs.forEach { t -> androidx.compose.runtime.key(t) { TabItem(t, t == current, Modifier.width(itemW)) { onTab(t) } } }
        }
        // Soft fades at the edges where more tabs are waiting.
        val fadeW = 24.dp
        if (scroll.value > 0) Box(
            Modifier.align(Alignment.CenterStart).width(fadeW).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(c.card, c.card.copy(alpha = 0f)))),
        )
        if (scroll.value < scroll.maxValue) Box(
            Modifier.align(Alignment.CenterEnd).width(fadeW).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(c.card.copy(alpha = 0f), c.card))),
        )
    }
}

@Composable
private fun PlusButton(onPlus: () -> Unit) {
    val c = Stratas.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.accent, c.rose)))
                .border(4.dp, c.background, CircleShape)
                .clickable(onClick = onPlus),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Add, "Quick add", tint = c.onAccent, modifier = Modifier.size(28.dp)) }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Stratas.colors
    val color by animateColorAsState(if (selected) c.accent else c.subtext, tween(200), label = "tab")
    Column(
        modifier.height(66.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tab.icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        // The label shrinks a little rather than wrap or cut off, with five tabs or large system text.
        androidx.compose.foundation.text.BasicText(
            tab.label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp, color = color, textAlign = TextAlign.Center),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        )
    }
}

// ---------- Plus button ----------

/** Quick things to log without hunting for them. Only what fits the parts of life you picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAdd(onClose: () -> Unit, onHealth: (com.l1tjais.stratas.ui.health.HealthSheet) -> Unit, onPeople: (com.l1tjais.stratas.ui.people.PeopleSheet) -> Unit, onPlan: (com.l1tjais.stratas.ui.plans.PlanSheet) -> Unit, onMoney: (com.l1tjais.stratas.ui.money.MoneySheet) -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val context = LocalContext.current
    val a = env.answers
    val d = env.days
    var dialog by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quick add", style = MaterialTheme.typography.headlineSmall, color = c.text)
            if (a.hasArea(Area.Money)) {
                val safe = com.l1tjais.stratas.ui.money.rememberSafe().second
                val cur = a[Q.CURRENCY] ?: ""
                QuickRow(Icons.Outlined.AccountBalanceWallet, Tint.Gold, "I spent money", safe?.let { "${com.l1tjais.stratas.money.formatMoney(it.leftToday.coerceAtLeast(0.0), cur)} safe to spend today" } ?: "A few seconds: amount and what for") { onMoney(com.l1tjais.stratas.ui.money.MoneySheet.Spend) }
                QuickRow(Icons.Outlined.Savings, Tint.Sage, "Money came in", "Sold something, a gift: spend it, save it, or both") { onMoney(com.l1tjais.stratas.ui.money.MoneySheet.In) }
            }
            QuickRow(Icons.Outlined.Flag, Tint.Lavender, "My one thing today", d.text(Days.ONE) ?: "The one thing that matters") { dialog = "one" }
            if (a.hasArea(Area.People)) {
                val circle = com.l1tjais.stratas.ui.people.rememberCircle()
                if (circle.all().any { !it.paused }) {
                    QuickRow(Icons.Outlined.People, Tint.Rose, "We were in touch", "A call, a message, meeting up: one tap") { onPeople(com.l1tjais.stratas.ui.people.PeopleSheet.Log()) }
                    QuickRow(Icons.Outlined.EventNote, Tint.Rose, "Plan time together", "With who, what and when") { onPeople(com.l1tjais.stratas.ui.people.PeopleSheet.Plan()) }
                } else QuickRow(Icons.Outlined.People, Tint.Rose, "Someone who matters", "Their birthday, and how often to say hello") { onPeople(com.l1tjais.stratas.ui.people.PeopleSheet.Add) }
            }
            if (a.hasArea(Area.Plans)) {
                val n = com.l1tjais.stratas.ui.plans.rememberPlans().on(d.today()).size
                QuickRow(Icons.Outlined.EventNote, Tint.Lavender, "A plan", if (n == 0) "Today or any day, with a time if you like" else "$n today so far. Today or any day.") { onPlan(com.l1tjais.stratas.ui.plans.PlanSheet.Add(d.today())) }
            }
            if (a.hasArea(Area.Health)) {
                val hb = env.board
                if (!hb.healthHidden(com.l1tjais.stratas.health.HealthPart.Water)) QuickRow(Icons.Outlined.WaterDrop, Tint.Sky, "A glass of water", "${d.int(Days.WATER) ?: 0} today") {
                    d.put(Days.WATER, (d.int(Days.WATER) ?: 0) + 1)
                    Toast.makeText(context, "Glass ${d.int(Days.WATER)} logged", Toast.LENGTH_SHORT).show()
                    onClose()
                }
                if (!hb.healthHidden(com.l1tjais.stratas.health.HealthPart.Food)) QuickRow(Icons.Outlined.Restaurant, Tint.Coral, "A meal", "Two taps: which one, and what kind") { onHealth(com.l1tjais.stratas.ui.health.HealthSheet.Meal) }
                if (!hb.healthHidden(com.l1tjais.stratas.health.HealthPart.Moves)) QuickRow(Icons.Outlined.DirectionsRun, Tint.Sage, "A workout", "A walk, the gym, a home workout") { onHealth(com.l1tjais.stratas.ui.health.HealthSheet.Move()) }
                if (!hb.healthHidden(com.l1tjais.stratas.health.HealthPart.Weight)) QuickRow(Icons.Outlined.MonitorWeight, Tint.Rose, "My weight", "With a slider") { dialog = "weight" }
            }
            if (a.hasArea(Area.Mind)) StratasCard {
                SectionLabel("How I feel", Icons.Outlined.SelfImprovement, Tint.Sage.color)
                Spacer(Modifier.height(12.dp))
                CompositionLocalProvider(LocalTint provides Tint.Sage.color) { MoodRow(d.int(Days.MOOD), 34.dp) { d.put(Days.MOOD, it) } }
            }
            val todays = com.l1tjais.stratas.ui.habits.rememberHabits().forDay()
            if (a.hasArea(Area.Habits) && todays.isNotEmpty()) StratasCard {
                SectionLabel("Done today", Icons.Outlined.Repeat, Tint.Coral.color)
                Spacer(Modifier.height(6.dp))
                todays.forEach { h -> androidx.compose.runtime.key(h.id) { com.l1tjais.stratas.ui.habits.HabitTick(h, compact = true) } }
            }
        }
    }
    when (dialog) {
        "one" -> TextDialog("Your one thing today", "Like: go for a run", d.text(Days.ONE), oneThingIdeas(d)) { t ->
            if (t != null) {
                d.put(Days.ONE, t); d.put(Days.ONE_DONE, null)
                com.l1tjais.stratas.ui.progress.linkOneThing(com.l1tjais.stratas.data.Goals.get(context), d, t)
                onClose()
            }
            dialog = null
        }
        "weight" -> WeightDialog(d.lastWeight()?.second ?: a.float(Q.WEIGHT) ?: 70f, a.metric(), { dialog = null }) { d.put(Days.WEIGHT, it); dialog = null; onClose() }
    }
}

@Composable
private fun QuickRow(icon: ImageVector, tint: Tint, title: String, line: String, onClick: () -> Unit) {
    val c = Stratas.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.card).border(1.dp, c.line, RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(c.chip), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint.color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.text)
            Text(line, style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 1)
        }
        Icon(Icons.Outlined.Add, null, tint = c.subtext)
    }
}

// ---------- The other tabs ----------

/** Everything, in one place, grouped by part of life. Today stays light because this exists. */
@Composable
private fun LifePage(board: Board, phase: SkyPhase) {
    val a = LocalEnv.current.answers
    SkyPage(board, phase, null, "Your life") {
        Group(null, listOf(CardKind.Day, CardKind.Week, CardKind.ScreenTime, CardKind.Learning))
        Area.entries.filter { a.hasArea(it) }.forEach { area -> Group(area.title, CardKind.entries.filter { it.area == area }) }
        Group("Where you're heading", listOf(CardKind.Goals, CardKind.Goal))
    }
}

@Composable
private fun Group(title: String?, kinds: List<CardKind>) {
    // A label only when it says more than the card's own title.
    if (title != null && kinds.size > 1) {
        Spacer(Modifier.height(4.dp))
        SectionLabel(title)
    }
    CardGrid(kinds.map { Placed(it, true, it.tint) })
}

/** A tab for one part of life. For now it holds that part's cards; each part grows its own screen later. */
@Composable
private fun AreaPage(tab: Tab, board: Board, phase: SkyPhase) {
    val c = Stratas.colors
    val area = tab.area ?: return
    SkyPage(board, phase, null, area.title) {
        CardGrid(CardKind.entries.filter { it.area == area }.map { Placed(it, true, it.tint) })
        Text(
            "More for ${area.title.lowercase()} is on the way in a coming update.",
            style = MaterialTheme.typography.bodySmall,
            color = c.subtext,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

@Composable
internal fun WeekCard() {
    val env = LocalEnv.current
    val c = Stratas.colors
    val a = env.answers
    val d = env.days
    val today = d.today()
    val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val habits = com.l1tjais.stratas.ui.habits.rememberHabits().all().map { it.name }
    StratasCard {
        SectionLabel("Your week", Icons.Outlined.Insights)
        Spacer(Modifier.height(14.dp))
        WeekRow(null, week) { day ->
            Text(
                day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall,
                color = if (day == today) c.accent else c.subtext,
            )
        }
        WeekRow("One thing", week) { day -> Dot(d.text(Days.ONE, day) != null, d.text(Days.ONE_DONE, day) == "yes", Tint.Lavender) }
        if (a.hasArea(Area.Habits) && habits.isNotEmpty()) WeekRow("Habits", week) { day ->
            val n = d.doneHabits(day).count { it in habits }
            Text(if (n == 0) "·" else "$n", style = MaterialTheme.typography.titleSmall, color = if (n == 0) c.subtext else Tint.Coral.color)
        }
        if (a.hasArea(Area.Health)) WeekRow("Water", week) { day ->
            val n = d.int(Days.WATER, day) ?: 0
            Text(if (n == 0) "·" else "$n", style = MaterialTheme.typography.titleSmall, color = if (n == 0) c.subtext else Tint.Sky.color)
        }
        if (a.hasArea(Area.Mind)) WeekRow("Mood", week) { day ->
            val m = d.int(Days.MOOD, day)
            if (m == null) Text("·", style = MaterialTheme.typography.titleSmall, color = c.subtext)
            else Icon(Moods[m - 1].first, Moods[m - 1].second, tint = Tint.Sage.color, modifier = Modifier.size(20.dp))
        }
        env.insights?.let { ins ->
            WeekRow("Phone", week) { day ->
                val ms = ins.perDay.firstOrNull { it.date == day }?.screenMs
                Text(ms?.let { if (it < 3_600_000) "${it / 60_000}m" else "%.1fh".format(Locale.US, it / 3_600_000f).replace(".0h", "h") } ?: "·", style = MaterialTheme.typography.bodySmall, color = c.text, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Days fill in as you use Stratas.",
            style = MaterialTheme.typography.bodySmall,
            color = c.subtext,
        )
    }
}

@Composable
private fun WeekRow(label: String?, week: List<LocalDate>, cell: @Composable (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label ?: "", style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, modifier = Modifier.width(72.dp), maxLines = 1)
        week.forEach { day -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { cell(day) } }
    }
}

@Composable
private fun Dot(set: Boolean, done: Boolean, tint: Tint) {
    val c = Stratas.colors
    Box(
        Modifier.size(14.dp).clip(CircleShape)
            .background(if (done) tint.color else androidx.compose.ui.graphics.Color.Transparent)
            .border(2.dp, if (set) tint.color else c.chip, CircleShape),
    )
}
