package com.l1tjais.stratas.ui.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One question: a bold title, an optional line under it, then the answer. */
@Composable
fun Question(title: String, hint: String? = null, content: @Composable () -> Unit) {
    StratasCard {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Stratas.colors.text)
        if (hint != null) {
            Spacer(Modifier.height(4.dp))
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = Stratas.colors.subtext)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

/** A pill you tap to choose. Chosen pills fill with the accent color and get a tick. */
@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Stratas.colors
    val bg by animateColorAsState(if (selected) c.accent else c.chip, tween(180), label = "pill")
    val fg by animateColorAsState(if (selected) c.onAccent else c.text, tween(180), label = "pillText")
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(Icons.Outlined.Check, null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), color = fg)
    }
}

/** Pick any number of options. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Pills(options: List<String>, isSelected: (String) -> Boolean, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { Pill(it, isSelected(it)) { onToggle(it) } }
    }
}

/** Pick one option; tapping the chosen one again clears it. */
@Composable
fun OnePill(options: List<String>, value: String?, onPick: (String?) -> Unit) =
    Pills(options, { it == value }) { onPick(if (it == value) null else it) }

@Composable
fun TextAnswer(
    value: String?,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    suffix: String? = null,
    singleLine: Boolean = true,
) {
    val c = Stratas.colors
    // Typed text is kept here so the cursor doesn't jump while the answer saves.
    var text by remember { mutableStateOf(value ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { new ->
            val clean = if (number) new.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.') else new
            text = clean; onChange(clean)
        },
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = c.subtext) },
        suffix = suffix?.let { { Text(it, color = c.subtext) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text,
            capitalization = if (number) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
        ),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.chip, cursorColor = c.accent,
            focusedContainerColor = c.chip.copy(alpha = 0.35f), unfocusedContainerColor = c.chip.copy(alpha = 0.35f),
        ),
    )
}

/** A time like 07:30, chosen on a clock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeAnswer(label: String, value: String?, fallback: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Stratas.colors
    var open by remember { mutableStateOf(false) }
    val shown = value ?: fallback
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.chip)
            .clickable { open = true }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.subtext)
        Text(shown, style = MaterialTheme.typography.headlineSmall, color = if (value == null) c.subtext else c.text)
    }
    if (open) {
        val (h, m) = shown.split(":").map { it.toInt() }
        val state = rememberTimePickerState(h, m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = c.card,
            confirmButton = {
                AccentButton("Set", { onChange("%02d:%02d".format(state.hour, state.minute)); open = false })
            },
            dismissButton = { TextButton({ open = false }) { Text("Cancel", color = c.subtext) } },
            text = {
                TimePicker(
                    state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = c.chip, selectorColor = c.accent, timeSelectorSelectedContainerColor = c.accent,
                        timeSelectorSelectedContentColor = c.onAccent, clockDialSelectedContentColor = c.onAccent,
                    ),
                )
            },
        )
    }
}

/** A date, such as a birthday. Saved as 1998-04-21. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateAnswer(value: String?, placeholder: String, onChange: (String?) -> Unit) {
    val c = Stratas.colors
    var open by remember { mutableStateOf(false) }
    val date = value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.chip)
            .clickable { open = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            date?.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault())) ?: placeholder,
            style = MaterialTheme.typography.bodyLarge,
            color = if (date == null) c.subtext else c.text,
        )
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: LocalDate.of(2000, 1, 1)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                AccentButton("Set", {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                })
            },
            dismissButton = { TextButton({ open = false }) { Text("Cancel", color = c.subtext) } },
        ) { DatePicker(state) }
    }
}

/** A slider for an amount such as hours, showing the value as words. */
@Composable
fun AmountSlider(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, label: (Float) -> String, onChange: (Float) -> Unit) {
    val c = Stratas.colors
    Column {
        Text(label(value), style = MaterialTheme.typography.headlineSmall, color = c.text)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.chip, activeTickColor = c.onAccent.copy(alpha = 0.3f), inactiveTickColor = c.subtext.copy(alpha = 0.3f)),
        )
    }
}

/** A big tile for choosing a part of life to cover. */
@Composable
fun AreaTile(icon: ImageVector, title: String, line: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Stratas.colors
    val bg by animateColorAsState(if (selected) c.accent.copy(alpha = 0.16f) else c.card, tween(200), label = "tile")
    val border by animateColorAsState(if (selected) c.accent else c.line, tween(200), label = "tileBorder")
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (selected) c.accent else c.subtext, modifier = Modifier.size(26.dp))
            Spacer(Modifier.weight(1f))
            if (selected) Icon(Icons.Outlined.Check, null, tint = c.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = c.text)
        Spacer(Modifier.height(2.dp))
        Text(line, style = MaterialTheme.typography.bodySmall, color = c.subtext)
    }
}

@Composable
fun SmallButtons(primary: String, onPrimary: () -> Unit, secondary: String? = null, onSecondary: () -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AccentButton(primary, onPrimary)
        if (secondary != null) SoftButton(secondary, onSecondary)
    }
}
