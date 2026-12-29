package com.l1tjais.stratas.ui.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.SliderState
import androidx.compose.runtime.SideEffect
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
    val step = (range.endInclusive - range.start) / (steps + 1)
    ValueSlider(value, value, range, step, label, onChange)
}

/**
 * The main way to answer "how much", "what time" and "how strongly": a big value on top and a
 * slider under it, with small minus and plus buttons for fine tuning. [value] null means "not
 * answered yet": the slider rests on [default] and the value shows faded until you move it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueSlider(
    value: Float?,
    default: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    label: (Float) -> String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    detail: ((Float) -> String)? = null,
    ends: Pair<String, String>? = null,
    onClear: (() -> Unit)? = null,
) {
    val c = Stratas.colors
    val shown = (value ?: default).coerceIn(range)
    fun snap(v: Float) = (range.start + Math.round((v - range.start) / step) * step).coerceIn(range)
    val count = Math.round((range.endInclusive - range.start) / step)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label(shown), style = MaterialTheme.typography.headlineSmall, color = if (value == null) c.subtext.copy(alpha = 0.7f) else c.text)
                val line = if (value == null) "Slide to answer" else detail?.invoke(shown)
                if (line != null) Text(line, style = MaterialTheme.typography.bodySmall, color = c.subtext)
            }
            StepButton("−") { onChange(snap(shown - step)) }
            Spacer(Modifier.width(8.dp))
            StepButton("+") { onChange(snap(shown + step)) }
        }
        val thumbColor = if (value == null) c.subtext else c.accent
        val colors = SliderDefaults.colors(
            thumbColor = thumbColor,
            activeTrackColor = if (value == null) c.subtext.copy(alpha = 0.5f) else c.accent,
            inactiveTrackColor = c.chip,
            activeTickColor = c.onAccent.copy(alpha = 0.35f),
            inactiveTickColor = c.subtext.copy(alpha = 0.35f),
        )
        val steps = if (count <= 12) count - 1 else 0 // tick marks only when there are few stops
        val state = remember(range, steps) { SliderState(shown, steps, range) }
        SideEffect { if (state.value != shown) state.value = shown }
        Slider(
            state = state,
            onValueChange = { onChange(snap(it)) },
            colors = colors,
            interactionSource = remember { MutableInteractionSource() },
            // A soft round knob, to match the rounded cards.
            thumb = {
                Box(
                    Modifier.size(26.dp).clip(RoundedCornerShape(50)).background(thumbColor)
                        .border(4.dp, c.card, RoundedCornerShape(50)),
                )
            },
            track = { SliderDefaults.Track(sliderState = it, colors = colors, thumbTrackGapSize = 0.dp) },
        )
        if (ends != null || (onClear != null && value != null)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ends?.first ?: "", style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.weight(1f))
                if (onClear != null && value != null) {
                    Text(
                        "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.accent,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClear).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(ends?.second ?: "", style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    val c = Stratas.colors
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(c.chip).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleMedium, color = c.text) }
}

/** A time of day on a slider, in 15-minute steps. [from] and [to] are minutes and may pass midnight (like 20:00 to 03:00). */
@Composable
fun TimeSlider(value: String?, default: String, from: Int, to: Int, onChange: (String) -> Unit, detail: ((String) -> String)? = null) {
    fun toMin(t: String): Int {
        val (h, m) = t.split(":").map { it.toInt() }
        val v = h * 60 + m
        return if (v < from) v + 1440 else v
    }
    fun fmt(v: Float): String { val m = Math.round(v).mod(1440); return "%02d:%02d".format(m / 60, m % 60) }
    ValueSlider(
        value = value?.let { toMin(it).toFloat() },
        default = toMin(default).toFloat(),
        range = from.toFloat()..to.toFloat(),
        step = 15f,
        label = ::fmt,
        onChange = { onChange(fmt(it)) },
        detail = detail?.let { d -> { v: Float -> d(fmt(v)) } },
        ends = fmt(from.toFloat()) to fmt(to.toFloat()),
    )
}

/** A big tile for choosing a part of life to cover. */
@Composable
fun AreaTile(icon: ImageVector, title: String, line: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Stratas.colors
    val bg by animateColorAsState(if (selected) c.accent.copy(alpha = 0.16f) else c.card, tween(200), label = "tile")
    val border by animateColorAsState(if (selected) c.accent else c.line, tween(200), label = "tileBorder")
    Column(
        modifier
            .fillMaxHeight()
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
