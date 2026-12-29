package com.l1tjais.stratas.ui.people

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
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
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.Away
import com.l1tjais.stratas.data.Circle
import com.l1tjais.stratas.people.Cost
import com.l1tjais.stratas.people.FreeTime
import com.l1tjais.stratas.people.Note
import com.l1tjais.stratas.people.NoteKind
import com.l1tjais.stratas.people.PeopleKeys
import com.l1tjais.stratas.people.PeoplePart
import com.l1tjais.stratas.people.Person
import com.l1tjais.stratas.people.Relation
import com.l1tjais.stratas.people.Rhythms
import com.l1tjais.stratas.people.Special
import com.l1tjais.stratas.people.Together
import com.l1tjais.stratas.people.Way
import com.l1tjais.stratas.people.YearlyDate
import com.l1tjais.stratas.people.everyWords
import com.l1tjais.stratas.people.gapWords
import com.l1tjais.stratas.people.ideasFor
import com.l1tjais.stratas.people.lastWords
import com.l1tjais.stratas.people.peopleHidden
import com.l1tjais.stratas.people.peopleLead
import com.l1tjais.stratas.people.setPeopleHidden
import com.l1tjais.stratas.people.whenWords
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.LocalTint
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.money.MoneySheetFrame
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Pills
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.TimeSlider
import com.l1tjais.stratas.ui.setup.ValueSlider
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.Year
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Which people sheet is open, from the People page, a card on Today or the plus button. */
sealed interface PeopleSheet {
    data object Add : PeopleSheet
    data class Show(val id: String) : PeopleSheet
    data class Edit(val id: String) : PeopleSheet
    data class Log(val id: String? = null) : PeopleSheet
    data class Plan(val id: String? = null, val text: String? = null) : PeopleSheet
    data object Settings : PeopleSheet
}

@Composable
fun rememberCircle(): Circle {
    val context = LocalContext.current
    return remember { Circle.get(context) }
}

/** Opens whichever people sheet is asked for. [onChange] moves to another sheet, or null to close. */
@Composable
fun PeopleSheets(sheet: PeopleSheet, onChange: (PeopleSheet?) -> Unit) {
    val close = { onChange(null) }
    when (sheet) {
        PeopleSheet.Add -> PersonEditor(null, close) { id -> onChange(PeopleSheet.Show(id)) }
        is PeopleSheet.Edit -> PersonEditor(sheet.id, { onChange(PeopleSheet.Show(sheet.id)) }) { onChange(PeopleSheet.Show(sheet.id)) }
        is PeopleSheet.Show -> PersonSheet(sheet.id, onChange)
        is PeopleSheet.Log -> LogSheet(sheet.id, close)
        is PeopleSheet.Plan -> PlanSheet(sheet.id, sheet.text, close)
        PeopleSheet.Settings -> SettingsSheet(close)
    }
}

// ---------- Calling and messaging ----------

/** Opens the phone app with their number ready. Stratas never calls by itself. */
fun dial(context: Context, phone: String) {
    Away.markOwnTrip()
    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(context, "No phone app found", Toast.LENGTH_SHORT).show() }
}

/** Opens your messages with them, so you can say hello. */
fun sendMessage(context: Context, phone: String) {
    Away.markOwnTrip()
    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(phone))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(context, "No messages app found", Toast.LENGTH_SHORT).show() }
}

/**
 * Android's own contact picker, for one person at a time. Stratas only gets the name and number
 * of the one contact you pick: it never reads your other contacts, calls or messages.
 */
private class PickOneContact : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) =
        Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data
}

private fun readPicked(context: Context, uri: Uri): Pair<String?, String?>? = runCatching {
    context.contentResolver.query(
        uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null,
    )?.use { c -> if (c.moveToFirst()) c.getString(0) to c.getString(1) else null }
}.getOrNull()

@Composable
fun rememberContactPicker(onPicked: (name: String?, phone: String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(PickOneContact()) { uri ->
        if (uri != null) readPicked(context, uri)?.let { (n, p) -> onPicked(n, p) }
            ?: Toast.makeText(context, "Couldn't read that contact. You can type it instead.", Toast.LENGTH_LONG).show()
    }
    return {
        Away.markOwnTrip()
        runCatching { launcher.launch(Unit) }.onFailure { Toast.makeText(context, "Your phone has no contact picker. Type the name instead.", Toast.LENGTH_LONG).show() }
    }
}

// ---------- Adding and changing someone ----------

private val LastTalk = listOf("Today" to 0, "This week" to 3, "This month" to 14, "Longer ago" to 60, "Not sure" to null)

/** The rhythm slider: 0 is "no rhythm", then the rhythms from every 3 days to once a year. */
@Composable
fun RhythmSlider(every: Int?, onChange: (Int?) -> Unit) {
    val i = every?.let { e -> Rhythms.indexOfFirst { it >= e }.let { if (it < 0) Rhythms.size else it + 1 } } ?: 0
    ValueSlider(
        i.toFloat(), 0f, 0f..Rhythms.size.toFloat(), 1f,
        { v -> v.toInt().let { if (it == 0) "No rhythm" else everyWords(Rhythms[it - 1]) } },
        { v -> onChange(v.toInt().let { if (it == 0) null else Rhythms[it - 1] }) },
        detail = { v -> if (v.toInt() == 0) "Stratas won't bring them up, only their dates" else "Stratas suggests saying hello when it's been that long" },
    )
}

@Composable
private fun PersonEditor(id: String?, onClose: () -> Unit, onSaved: (String) -> Unit) {
    val circle = rememberCircle()
    val today = LocalEnv.current.days.today()
    val old = id?.let { circle.find(it) }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var nameKey by remember { mutableIntStateOf(0) }
    var phone by remember { mutableStateOf(old?.phone) }
    var relation by remember { mutableStateOf(old?.relation) }
    var birthday by remember { mutableStateOf(old?.birthday) }
    var every by remember { mutableStateOf(if (old == null) 30 else old.every) }
    var everyTouched by remember { mutableStateOf(old != null) }
    var last by remember { mutableStateOf<String?>(null) }
    val pick = rememberContactPicker { n, p ->
        if (!n.isNullOrBlank() && name.isBlank()) { name = n; nameKey++ }
        phone = p ?: phone
    }
    MoneySheetFrame(onClose, if (old == null) "Add someone" else "Change ${old.name}") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SoftButton(if (phone == null) "Pick from contacts" else "Pick another contact", pick)
            if (phone != null) Text(phone ?: "", style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, maxLines = 1)
        }
        androidx.compose.runtime.key(nameKey) { TextAnswer(name, { name = it }, "Their name") }
        SectionLabel("Who they are to you")
        OnePill(Relation.entries.map { it.label }, relation?.label) { l ->
            relation = Relation.of(l)
            if (!everyTouched) every = relation?.defaultEvery ?: 30
        }
        SectionLabel("How often you'd like to be in touch")
        RhythmSlider(every) { every = it; everyTouched = true }
        SectionLabel("Birthday")
        BirthdayInput(birthday) { birthday = it }
        if (old == null) {
            SectionLabel("When were you last in touch?")
            OnePill(LastTalk.map { it.first }, last) { last = it }
        }
        if (phone != null) Small("Their number stays on this phone. Stratas only opens your phone or messages app when you tap Call or Message.", 3)
        AccentButton("Save", {
            if (name.isBlank()) return@AccentButton
            val p = (old ?: Person(Circle.newId(), name.trim(), relation, added = today)).copy(
                name = name.trim(), relation = relation, birthday = birthday, every = every, phone = phone?.trim()?.takeIf { it.isNotEmpty() },
            )
            if (old == null) {
                circle.add(p)
                LastTalk.firstOrNull { it.first == last }?.let { (_, ago) -> circle.setLastGuess(p.id, ago, today) }
            } else circle.update(p)
            onSaved(p.id)
        }, Modifier.fillMaxWidth())
    }
}

/**
 * A birthday or yearly date: month and day on sliders, and the year only if you know it.
 * 29 February is allowed; in other years it's marked on 28 February.
 */
@Composable
fun BirthdayInput(value: YearlyDate?, label: String = "Add birthday", compact: Boolean = false, title: String = "Birthday", onChange: (YearlyDate?) -> Unit) {
    var open by remember { mutableStateOf(value != null && !compact) }
    val c = Stratas.colors
    if (!open) {
        if (value != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.text)
                val next = value.next(LocalDate.now())
                Text(value.words() + (value.yearsAt(next)?.let { " · turns $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = c.subtext)
            }
            Text("Change", style = MaterialTheme.typography.labelMedium, color = c.accent,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = true }.padding(horizontal = 8.dp, vertical = 6.dp))
        } else SoftButton(label, { open = true })
        return
    }
    val month = value?.month ?: 1
    val day = value?.day ?: 1
    fun set(m: Int, d: Int, y: Int?) {
        var dd = d.coerceIn(1, YearlyDate.maxDay(m))
        // A full date must be real: no 29 February in a year without one.
        if (y != null && m == 2 && dd == 29 && !Year.isLeap(y.toLong())) dd = 28
        onChange(YearlyDate(m, dd, y))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ValueSlider(value?.month?.toFloat(), 1f, 1f..12f, 1f, { Month.of(it.toInt()).getDisplayName(TextStyle.FULL, Locale.getDefault()) }, { set(it.toInt(), day, value?.year) })
        ValueSlider(value?.day?.toFloat(), 1f, 1f..YearlyDate.maxDay(month).toFloat(), 1f, { "Day ${it.toInt()}" }, { set(month, it.toInt(), value?.year) },
            detail = { v -> if (month == 2 && v.toInt() == 29) "In other years, Stratas marks it on 28 February" else "" })
        val thisYear = LocalDate.now().year
        ValueSlider(value?.year?.toFloat(), 1995f, 1930f..thisYear.toFloat(), 1f, { if (value?.year == null) "Year, if you know it" else "${it.toInt()}" }, { set(month, day, it.toInt()) },
            detail = { v -> "Turns ${YearlyDate(month, day.coerceAtMost(YearlyDate.maxDay(month)), v.toInt()).let { d -> d.yearsAt(d.next(LocalDate.now())) }} next time" },
            onClear = if (value?.year != null) ({ set(month, day, null) }) else null)
        Text(
            "Remove",
            style = MaterialTheme.typography.labelMedium, color = c.accent,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onChange(null); open = false }.padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }
}

fun YearlyDate.words(): String {
    val m = Month.of(month).getDisplayName(TextStyle.FULL, Locale.getDefault())
    return "$day $m" + (year?.let { " $it" } ?: "")
}

// ---------- One person ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonSheet(id: String, onChange: (PeopleSheet?) -> Unit) {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val context = LocalContext.current
    val c = Stratas.colors
    val today = env.days.today()
    val p = circle.find(id) ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { onChange(null) }; return }
    var confirm by remember { mutableStateOf(false) }
    var addingDate by remember { mutableStateOf(false) }
    val rose = Tint.Rose.color
    MoneySheetFrame({ onChange(null) }, p.name) {
        Small(listOfNotNull(p.relation?.label, everyWords(p.every), if (p.paused) "Paused" else null).joinToString(" · "), 2)
        if (p.phone != null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Call", { dial(context, p.phone) })
            SoftButton("Message", { sendMessage(context, p.phone) })
        }
        // Being in touch, in one tap.
        StratasCard {
            SectionLabel("We were in touch", color = rose)
            Spacer(Modifier.height(4.dp))
            Small(p.lastWords(today), 2)
            Spacer(Modifier.height(12.dp))
            var yesterday by remember { mutableStateOf(false) }
            OnePill(listOf("Today", "Yesterday"), if (yesterday) "Yesterday" else "Today") { yesterday = it == "Yesterday" }
            Spacer(Modifier.height(10.dp))
            androidx.compose.runtime.CompositionLocalProvider(LocalTint provides rose) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Way.logged.forEach { w ->
                        MiniPill(w.label, {
                            val day = if (yesterday) today.minusDays(1) else today
                            circle.logTouch(p.id, w, day)
                            Toast.makeText(context, "Nice. Saved for ${p.name}.", Toast.LENGTH_SHORT).show()
                        }, filled = false)
                    }
                }
            }
            val recent = p.log.filter { !it.guess }.takeLast(4).reversed()
            if (recent.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                recent.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("${t.way.label} · ${dayWords(today, t.day)}", style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                        if (t.from == null) IconButton({ circle.update(p.id) { q -> q.copy(log = q.log - t) } }) { Icon(Icons.Outlined.Close, "Remove", tint = c.subtext, modifier = Modifier.size(16.dp)) }
                    }
                }
            }
        }
        // What to remember about them.
        NotesCard(p)
        // Birthday and other dates.
        StratasCard {
            SectionLabel("Dates", color = rose)
            Spacer(Modifier.height(10.dp))
            BirthdayInput(p.birthday, compact = true) { b -> circle.update(p.id) { it.copy(birthday = b) } }
            p.dates.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                        Text(s.date.words(), style = MaterialTheme.typography.bodySmall, color = c.subtext)
                    }
                    IconButton({ circle.update(p.id) { it.copy(dates = it.dates - s) } }) { Icon(Icons.Outlined.Close, "Remove", tint = c.subtext, modifier = Modifier.size(18.dp)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (addingDate) DateEditor({ addingDate = false }) { s -> circle.update(p.id) { it.copy(dates = it.dates + s) }; addingDate = false }
            else SoftButton(if (p.isPartner && p.dates.none { it.label.contains("nniversary") }) "Add your anniversary" else "Add another date", { addingDate = true })
        }
        StratasCard {
            SectionLabel("How often", color = rose)
            Spacer(Modifier.height(8.dp))
            RhythmSlider(p.every) { e -> circle.update(p.id) { it.copy(every = e) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Plan something", { onChange(PeopleSheet.Plan(p.id)) })
            SoftButton("Edit", { onChange(PeopleSheet.Edit(p.id)) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton(if (p.paused) "Unpause" else "Pause", { circle.update(p.id) { it.copy(paused = !it.paused) } })
            SoftButton("Remove", { confirm = true })
        }
        Small(
            if (p.paused) "Paused: Stratas won't bring ${p.name} up, and their dates stay quiet, until you unpause."
            else "Pausing keeps everything, and Stratas stops bringing ${p.name} up. No one is told.",
            3,
        )
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = c.card,
        title = { Text("Remove ${p.name}?", color = c.text) },
        text = { Text("Their dates, notes and the times you were in touch are deleted from this phone.", color = c.subtext) },
        confirmButton = { TextButton({ confirm = false; circle.remove(p.id); onChange(null) }) { Text("Remove", color = c.accent) } },
        dismissButton = { TextButton({ confirm = false }) { Text("Keep", color = c.subtext) } },
    )
}

fun dayWords(today: LocalDate, day: LocalDate): String {
    val n = java.time.temporal.ChronoUnit.DAYS.between(day, today)
    return when {
        n == 0L -> "today"
        n == 1L -> "yesterday"
        n < 7 -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        else -> day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}

@Composable
private fun DateEditor(onCancel: () -> Unit, onSave: (Special) -> Unit) {
    var label by remember { mutableStateOf<String?>("Anniversary") }
    var own by remember { mutableStateOf("") }
    var date by remember { mutableStateOf<YearlyDate?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OnePill(listOf("Anniversary", "Name day", "Other"), label) { label = it }
        if (label == "Other") TextAnswer(own, { own = it }, "What's the day?")
        BirthdayInput(date, "Pick the day") { date = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Add", {
                val l = (if (label == "Other") own.trim() else label)?.takeIf { it.isNotEmpty() } ?: return@AccentButton
                val d = date ?: return@AccentButton
                onSave(Special(Circle.newId(), l, d))
            })
            SoftButton("Cancel", onCancel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotesCard(p: Person) {
    val circle = rememberCircle()
    val c = Stratas.colors
    val today = LocalEnv.current.days.today()
    var kind by remember { mutableStateOf(NoteKind.Ask) }
    var text by remember { mutableStateOf("") }
    var key by remember { mutableIntStateOf(0) }
    StratasCard {
        SectionLabel("Worth remembering", color = Tint.Rose.color)
        Spacer(Modifier.height(4.dp))
        Small("Gift ideas, things to ask about next time, what they like. Only on this phone.", 3)
        NoteKind.entries.forEach { k ->
            val list = p.notes(k)
            if (list.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(k.plural, style = MaterialTheme.typography.labelLarge, color = c.subtext)
                list.forEach { n ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(n.text, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                        IconButton({ circle.update(p.id) { it.copy(notes = it.notes - n) } }) {
                            Icon(Icons.Outlined.Close, if (k == NoteKind.Ask) "Asked" else "Remove", tint = c.subtext, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OnePill(NoteKind.entries.map { it.label }, kind.label) { l -> NoteKind.entries.firstOrNull { it.label == l }?.let { kind = it } }
        Spacer(Modifier.height(10.dp))
        androidx.compose.runtime.key(key) {
            TextAnswer("", { text = it }, when (kind) { NoteKind.Gift -> "Like: a book by their favorite author"; NoteKind.Ask -> "Like: how the new job is going"; NoteKind.Remember -> "Like: doesn't eat meat" })
        }
        Spacer(Modifier.height(10.dp))
        SoftButton("Add", {
            if (text.isNotBlank()) {
                circle.update(p.id) { it.copy(notes = it.notes + Note(Circle.newId(), kind, text.trim(), today)) }
                text = ""; key++
            }
        })
    }
}

// ---------- Logging and planning ----------

@Composable
private fun LogSheet(id: String?, onClose: () -> Unit) {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val context = LocalContext.current
    val today = env.days.today()
    val people = circle.all().filter { !it.paused }
    var who by remember { mutableStateOf(id ?: people.firstOrNull()?.id) }
    var way by remember { mutableStateOf(Way.Call) }
    var yesterday by remember { mutableStateOf(false) }
    MoneySheetFrame(onClose, "Who were you in touch with?") {
        if (people.isEmpty()) { Small("Add someone first, from the People page.", 2); return@MoneySheetFrame }
        Pills(people.map { it.name }, { n -> people.firstOrNull { it.id == who }?.name == n }) { n -> who = people.firstOrNull { it.name == n }?.id }
        SectionLabel("How")
        OnePill(Way.logged.map { it.label }, way.label) { l -> Way.logged.firstOrNull { it.label == l }?.let { way = it } }
        OnePill(listOf("Today", "Yesterday"), if (yesterday) "Yesterday" else "Today") { yesterday = it == "Yesterday" }
        AccentButton("Save", {
            val p = circle.find(who) ?: return@AccentButton
            circle.logTouch(p.id, way, if (yesterday) today.minusDays(1) else today)
            Toast.makeText(context, "Saved. Nice to stay close to ${p.name}.", Toast.LENGTH_SHORT).show()
            onClose()
        }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PlanSheet(id: String?, idea: String?, onClose: () -> Unit) {
    val env = LocalEnv.current
    val circle = rememberCircle()
    val context = LocalContext.current
    val today = env.days.today()
    val people = circle.all().filter { !it.paused }
    var who by remember { mutableStateOf(listOfNotNull(id ?: circle.partner()?.id)) }
    var what by remember { mutableStateOf(idea ?: "") }
    var whatKey by remember { mutableIntStateOf(0) }
    var inDays by remember { mutableStateOf<Float?>(null) }
    var time by remember { mutableStateOf<String?>(null) }
    var timed by remember { mutableStateOf(false) }
    MoneySheetFrame(onClose, "Plan time together") {
        if (people.isEmpty()) { Small("Add someone first, from the People page.", 2); return@MoneySheetFrame }
        SectionLabel("With")
        Pills(people.map { it.name }, { n -> people.any { it.name == n && it.id in who } }) { n ->
            val pid = people.firstOrNull { it.name == n }?.id ?: return@Pills
            who = if (pid in who) who - pid else who + pid
        }
        SectionLabel("What")
        androidx.compose.runtime.key(whatKey) { TextAnswer(what, { what = it }, "Like: dinner and a walk") }
        val partner = who.any { w -> circle.find(w)?.isPartner == true }
        val ideas = ideasFor(today, partner, null, null, n = 4).map { it.text }
        Pills(ideas, { it == what }) { what = it; whatKey++ }
        SectionLabel("When")
        ValueSlider(inDays, 0f, 0f..90f, 1f, { v -> today.plusDays(v.toLong()).let { d -> whenWords(today, d).replaceFirstChar { it.uppercase() } + " · " + d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) } }, { inDays = it })
        OnePill(listOf("Any time", "At a time"), if (timed) "At a time" else "Any time") { timed = it == "At a time" }
        if (timed) TimeSlider(time, "19:00", 6 * 60, 23 * 60 + 45, { time = it })
        AccentButton("Save", {
            if (who.isEmpty() || what.isBlank()) {
                Toast.makeText(context, if (who.isEmpty()) "Pick who it's with" else "Say what you'll do", Toast.LENGTH_SHORT).show()
                return@AccentButton
            }
            val day = today.plusDays((inDays ?: 0f).toLong())
            circle.addPlan(Together(Circle.newId(), who, what.trim(), day, if (timed) time?.let { runCatching { LocalTime.parse(it) }.getOrNull() } else null))
            Toast.makeText(context, "Planned. It shows in Your day ${whenWords(today, day)}.", Toast.LENGTH_LONG).show()
            onClose()
        }, Modifier.fillMaxWidth())
    }
}

// ---------- Settings ----------

@Composable
private fun SettingsSheet(onClose: () -> Unit) {
    val board = LocalEnv.current.board
    MoneySheetFrame(onClose, "People settings") {
        StratasCard {
            SectionLabel("What the People page shows")
            Spacer(Modifier.height(10.dp))
            Pills(PeoplePart.entries.map { it.label }, { l -> !board.peopleHidden(PeoplePart.entries.first { it.label == l }) }) { l ->
                val p = PeoplePart.entries.first { it.label == l }
                board.setPeopleHidden(p, !board.peopleHidden(p))
            }
        }
        StratasCard {
            SectionLabel("On Today")
            Spacer(Modifier.height(10.dp))
            OnePill(listOf("Suggest who to reach out to", "Only on the People page"), if (board[PeopleKeys.ON_TODAY] == "off") "Only on the People page" else "Suggest who to reach out to") {
                board[PeopleKeys.ON_TODAY] = if (it == "Only on the People page") "off" else null
            }
            Spacer(Modifier.height(8.dp))
            Small("Birthdays always show on the day.", 2)
        }
        StratasCard {
            SectionLabel("Heads-up before birthdays and dates")
            Spacer(Modifier.height(8.dp))
            ValueSlider(board.peopleLead.toFloat(), 3f, 1f..14f, 1f, { if (it.toInt() == 1) "1 day before" else "${it.toInt()} days before" }, { board[PeopleKeys.LEAD] = it.toInt().toString() },
                detail = { "For your partner, at least a week, so there's time for a gift" })
        }
        Small("Everything about the people in your life stays on this phone. Stratas never reads your contacts, calls or messages.", 3)
    }
}

/** A round initial, in the person's color. */
@Composable
fun Initial(p: Person, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val tint = tintOf(p).color
    Box(Modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
        Text(p.name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = tint, textAlign = TextAlign.Center)
    }
}

fun tintOf(p: Person): Tint = when (p.relation) {
    Relation.Partner -> Tint.Rose
    Relation.Family -> Tint.Gold
    Relation.Friend -> Tint.Sky
    Relation.Work -> Tint.Sage
    else -> Tint.Lavender
}

