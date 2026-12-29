package com.l1tjais.stratas.ui.health

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BakeryDining
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.SoupKitchen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.health.CALORIE_FLOOR
import com.l1tjais.stratas.health.HealthKeys
import com.l1tjais.stratas.health.HealthLink
import com.l1tjais.stratas.health.HealthPart
import com.l1tjais.stratas.health.KG_TO_LB
import com.l1tjais.stratas.health.Meal
import com.l1tjais.stratas.health.Move
import com.l1tjais.stratas.health.addMeal
import com.l1tjais.stratas.health.addMove
import com.l1tjais.stratas.health.autoTickHabits
import com.l1tjais.stratas.health.caloriesOn
import com.l1tjais.stratas.health.gentlePace
import com.l1tjais.stratas.health.gentleWeeks
import com.l1tjais.stratas.health.healthHidden
import com.l1tjais.stratas.health.healthyMinKg
import com.l1tjais.stratas.health.setHealthHidden
import com.l1tjais.stratas.health.sleepMinutes
import com.l1tjais.stratas.health.sleepWords
import com.l1tjais.stratas.health.steps
import com.l1tjais.stratas.health.stepsWords
import com.l1tjais.stratas.health.weightTrend
import com.l1tjais.stratas.health.weightWords
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.WeightDialog
import com.l1tjais.stratas.ui.money.MoneySheetFrame
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Pills
import com.l1tjais.stratas.ui.setup.ValueSlider
import com.l1tjais.stratas.ui.setup.metric
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Opens whichever health sheet is asked for. [onChange] moves to another sheet, or null to close. */
@Composable
fun HealthSheets(sheet: HealthSheet, link: LinkState?, onChange: (HealthSheet?) -> Unit) {
    val env = LocalEnv.current
    val close = { onChange(null) }
    when (sheet) {
        HealthSheet.Weight -> {
            val start = env.days.lastWeight()?.second ?: env.answers.float(Q.WEIGHT) ?: 70f
            WeightDialog(start, env.answers.metric(), close) { kg -> env.days.put(Days.WEIGHT, kg); close() }
        }
        HealthSheet.Meal -> MealSheet(close)
        is HealthSheet.Move -> MoveSheet(sheet.idea, close)
        HealthSheet.Steps -> StepsSheet(close)
        HealthSheet.Sleep -> SleepSheet(close)
        HealthSheet.Plan -> PlanSheet(link, close)
    }
}

// ---------- A meal, in two taps ----------

/** What kind of meal it was. Plain words, none of them "bad". */
val MealKinds: List<Pair<String, ImageVector>> = listOf(
    "Home-cooked" to Icons.Outlined.SoupKitchen,
    "Fresh & light" to Icons.Outlined.Eco,
    "Quick bite" to Icons.Outlined.BakeryDining,
    "Takeaway" to Icons.Outlined.DeliveryDining,
    "Eating out" to Icons.Outlined.Fastfood,
    "Something sweet" to Icons.Outlined.Cake,
)

val MealNames = listOf("Breakfast", "Lunch", "Dinner", "Snack")

/** The meal that fits the time of day. */
fun mealNow(t: LocalTime = LocalTime.now()) = when (t.hour) {
    in 4..10 -> "Breakfast"
    in 11..14 -> "Lunch"
    in 17..21 -> "Dinner"
    else -> "Snack"
}

@Composable
private fun MealSheet(onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val c = Stratas.colors
    val calories = env.board.caloriesOn
    var meal by remember { mutableStateOf(mealNow()) }
    var kind by remember { mutableStateOf<String?>(null) }
    var kcal by remember { mutableStateOf("") }
    fun save(k: String) {
        env.days.addMeal(Meal(meal, k, kcal.toIntOrNull()?.takeIf { it in 1..5000 }))
        Toast.makeText(context, "$meal logged", Toast.LENGTH_SHORT).show()
        onClose()
    }
    MoneySheetFrame(onClose, "What did you eat?") {
        OnePill(MealNames, meal) { if (it != null) meal = it }
        SectionLabel(if (calories) "What kind" else "What kind (tap to save)")
        // Big tiles, two to a row: one tap and it's logged.
        MealKinds.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (k, icon) ->
                    val on = kind == k
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(if (on) c.accent.copy(alpha = 0.18f) else c.card)
                            .border(1.dp, if (on) c.accent else c.line, RoundedCornerShape(20.dp))
                            .clickable { if (calories) kind = k else save(k) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, null, tint = com.l1tjais.stratas.ui.home.Tint.Coral.color, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(k, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (calories) {
            OutlinedTextField(
                value = kcal, onValueChange = { kcal = it.filter(Char::isDigit).take(4) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Calories, if you know (optional)", color = c.subtext) },
                suffix = { Text("kcal", color = c.subtext) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.chip, cursorColor = c.accent, focusedContainerColor = c.card, unfocusedContainerColor = c.card, focusedTextColor = c.text, unfocusedTextColor = c.text),
            )
            AccentButton("Save", { kind?.let(::save) }, Modifier.fillMaxWidth())
            if (kind == null) Small("Pick what kind first.", 1)
        }
    }
}

// ---------- A workout ----------

val MoveTypes = listOf("Walk", "Run", "Gym", "Home workout", "Cycling", "Yoga", "Swim", "Dance", "Sport", "Stretching", "Hike", "Other")

@Composable
private fun MoveSheet(idea: MoveIdea?, onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    var type by remember { mutableStateOf(idea?.type ?: "Walk") }
    var minutes by remember { mutableStateOf((idea?.minutes ?: 30).toFloat()) }
    var justNow by remember { mutableStateOf(true) }
    MoneySheetFrame(onClose, "What did you do?") {
        Pills(MoveTypes, { it == type }) { type = it }
        SectionLabel("For how long")
        ValueSlider(minutes, 30f, 5f..180f, 5f, { "${it.toInt()} min" }, { minutes = it })
        OnePill(listOf("Just now", "Earlier today"), if (justNow) "Just now" else "Earlier today") { justNow = it == "Just now" }
        AccentButton("Save", {
            val time = if (justNow) LocalTime.now().minusMinutes(minutes.toLong()).withSecond(0).withNano(0) else null
            env.days.addMove(Move(if (type == "Other") "Workout" else type, minutes.toInt(), time))
            autoTickHabits(env.answers, env.days)
            Toast.makeText(context, "$type logged. Well done.", Toast.LENGTH_SHORT).show()
            onClose()
        }, Modifier.fillMaxWidth())
        Small("If your watch also records it, Stratas counts it once.", 2)
    }
}

// ---------- Steps and sleep by hand ----------

@Composable
private fun StepsSheet(onClose: () -> Unit) {
    val env = LocalEnv.current
    val d = env.days
    var n by remember { mutableStateOf(d.steps()?.toFloat()) }
    MoneySheetFrame(onClose, "Steps today") {
        ValueSlider(n, 5000f, 0f..30000f, 100f, { "${stepsWords(it.toInt())} steps" }, { n = it }, detail = { "About ${"%.1f".format(Locale.US, it * 0.75f / 1000f)} km" })
        Small("Your phone's own step count is usually in Samsung Health. Connecting it here fills this in by itself.", 3)
        AccentButton("Save", {
            n?.let { d.put(HealthKeys.STEPS, it.toInt()) }
            autoTickHabits(env.answers, d)
            onClose()
        }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun SleepSheet(onClose: () -> Unit) {
    val env = LocalEnv.current
    val d = env.days
    val shared = d.int(HealthKeys.HC_SLEEP)
    var h by remember { mutableStateOf(d.sleepMinutes()?.let { it / 60f }) }
    MoneySheetFrame(onClose, "How long did you sleep?") {
        ValueSlider(h, 7f, 2f..12f, 0.25f, { sleepWords(Math.round(it * 60)) }, { h = it })
        if (shared != null) Small("Your phone or watch says ${sleepWords(shared)}. What you set here counts instead.", 3)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Save", { h?.let { d.put(HealthKeys.SLEEP_MIN, Math.round(it * 60)) }; onClose() })
            if (d.int(HealthKeys.SLEEP_MIN) != null && shared != null) SoftButton("Use the watch's", { d.put(HealthKeys.SLEEP_MIN, null); onClose() })
        }
    }
}

// ---------- Settings: goals, what shows, filling in ----------

@Composable
private fun PlanSheet(link: LinkState?, onClose: () -> Unit) {
    val env = LocalEnv.current
    val a = env.answers
    val board = env.board
    val c = Stratas.colors
    val metric = a.metric()
    MoneySheetFrame(onClose, "Health settings") {
        val hideWeight = board.healthHidden(HealthPart.Weight)
        if (!hideWeight) StratasCard {
            SectionLabel("Weight goal")
            Spacer(Modifier.height(8.dp))
            val floor = healthyMinKg(a.float(Q.HEIGHT))
            val f = if (metric) 1f else KG_TO_LB
            val now = weightTrend(env.days.weights()).lastOrNull()?.trend ?: a.float(Q.WEIGHT)
            val goal = a.float(Q.GOAL_WEIGHT)
            ValueSlider(
                goal?.coerceAtLeast(floor)?.times(f), (now ?: 75f).coerceAtLeast(floor) * f, floor * f..maxOf(180f, floor + 20f) * f, if (metric) 0.5f else 1f,
                { weightWords(it / f, metric) }, { a.setNumber(Q.GOAL_WEIGHT, Math.round((it / f).coerceAtLeast(floor) * 10) / 10f) },
                detail = { v ->
                    val kg = v / f
                    if (now == null || kotlin.math.abs(kg - now) < 0.3f) "About where you are"
                    else "At a gentle ${weightWords(gentlePace(now), metric)} a week: about ${gentleWeeks(now, kg)} weeks, around " +
                        java.time.LocalDate.now().plusWeeks(gentleWeeks(now, kg).toLong()).format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
                },
                onClear = { a[Q.GOAL_WEIGHT] = null },
            )
            Spacer(Modifier.height(6.dp))
            Small("Stratas won't go below ${weightWords(floor, metric)}, the low end of a healthy weight for your height. It's not medical advice; a doctor can help you pick a goal.", 5)
        }
        StratasCard {
            SectionLabel("Every day")
            Spacer(Modifier.height(8.dp))
            Text("Steps", style = MaterialTheme.typography.titleSmall, color = c.text)
            ValueSlider(a.float(Q.STEPS_GOAL), 8000f, 2000f..20000f, 500f, { "${stepsWords(it.toInt())} steps" }, { a.setNumber(Q.STEPS_GOAL, it.toInt()) })
            Spacer(Modifier.height(10.dp))
            Text("Sleep", style = MaterialTheme.typography.titleSmall, color = c.text)
            ValueSlider(a.float(Q.SLEEP_GOAL), 8f, 5f..10f, 0.5f, { sleepWords(Math.round(it * 60)) + " a night" }, { a.setNumber(Q.SLEEP_GOAL, it) })
            Spacer(Modifier.height(10.dp))
            Text("Water", style = MaterialTheme.typography.titleSmall, color = c.text)
            ValueSlider(a.float(Q.WATER_GOAL), 8f, 4f..14f, 1f, { "${it.toInt()} glasses" }, { a.setNumber(Q.WATER_GOAL, it.toInt()) })
        }
        StratasCard {
            SectionLabel("Calories")
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Count calories", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Small("Off by default. When on, each meal gets an optional number.", 3)
                }
                Switch(board.caloriesOn, { board[HealthKeys.CALORIES] = if (it) "on" else null }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent))
            }
            if (board.caloriesOn) {
                Spacer(Modifier.height(10.dp))
                Text("A daily number, if you want one", style = MaterialTheme.typography.titleSmall, color = c.text)
                ValueSlider(a.float(Q.CALORIE_GOAL), 2000f, CALORIE_FLOOR.toFloat()..4000f, 50f, { "${"%,d".format(it.toInt())} kcal" }, { a.setNumber(Q.CALORIE_GOAL, it.toInt().coerceAtLeast(CALORIE_FLOOR)) }, onClear = { a[Q.CALORIE_GOAL] = null })
                Small("Stratas never suggests a number, and won't go below ${"%,d".format(CALORIE_FLOOR)}. What's right for you depends on you; a doctor or dietitian can help.", 4)
            }
        }
        StratasCard {
            SectionLabel("Show on the Health page")
            Spacer(Modifier.height(8.dp))
            Pills(HealthPart.entries.map { it.label }, { l -> !board.healthHidden(HealthPart.entries.first { it.label == l }) }) { l ->
                val p = HealthPart.entries.first { it.label == l }
                board.setHealthHidden(p, !board.healthHidden(p))
            }
            Spacer(Modifier.height(8.dp))
            Small("Hiding weight hides it everywhere in Stratas, including Today and the plus button. Your weigh-ins are kept, in case you want them back.", 4)
        }
        if (link != null && link.state != HealthLink.State.Missing) StratasCard {
            SectionLabel("Filling in by itself")
            Spacer(Modifier.height(8.dp))
            Small(
                if (link.connected) "Connected. Stratas reads steps, sleep, workouts" + (if (HealthLink.WEIGHT in link.granted) " and weight" else "") + " from Health Connect, where Samsung Health shares them. It never writes anything."
                else "Not connected. Connect to read steps, sleep, weight and workouts from Samsung Health and your watch.",
                5,
            )
            Spacer(Modifier.height(10.dp))
            if (link.connected) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Refresh", link.refresh)
                val context = LocalContext.current
                SoftButton("Change what it reads", { com.l1tjais.stratas.Away.markOwnTrip(); runCatching { context.startActivity(HealthLink.settingsIntent()) } })
            } else AccentButton("Connect", link.ask)
        }
        Small("Stratas helps you notice how you're doing. It isn't medical advice.", 2)
    }
}
