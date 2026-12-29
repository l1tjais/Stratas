package com.l1tjais.stratas.limits

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.UsageInsights
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyScene
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.duration
import com.l1tjais.stratas.ui.rememberSkyPhase
import com.l1tjais.stratas.ui.setup.hoursText
import kotlinx.coroutines.delay
import java.time.LocalTime

/**
 * The calm screen that covers an app once its time for today is used up.
 * Closing the app is the easy, obvious choice. More time is always there,
 * but each extra stretch today asks a little more (see [Ladder]).
 */
class BlockActivity : ComponentActivity() {
    private var pkg by mutableStateOf<String?>(null)
    private var granting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra(EXTRA_PKG)
        setContent {
            LimitsTheme {
                val p = pkg
                if (p != null) BlockScreen(p, onClose = ::goHome, onMore = { mins, why -> keepGoing(p, mins, why) })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pkg = intent.getStringExtra(EXTRA_PKG)
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun keepGoing(p: String, mins: Int, why: String?) {
        if (granting) return
        granting = true
        lifecycleScope.launch {
            // Counted from what's really been used today, so the extra minutes are always yours,
            // even if the app was already well past its limit (say, the limit was set late in the day).
            val used = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { Limits.usedToday(this@BlockActivity, p) }.getOrDefault(0L) }
            Limits.get(this@BlockActivity).grantExtra(p, mins, why, used)
            packageManager.getLaunchIntentForPackage(p)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            finish()
        }
    }

    companion object {
        const val EXTRA_PKG = "pkg"
    }
}

@Composable
internal fun BlockScreen(pkg: String, onClose: () -> Unit, onMore: (Int, String?) -> Unit, startAsking: Boolean = false) {
    val context = LocalContext.current
    val c = Stratas.colors
    val limits = remember { Limits.get(context) }
    val name = remember(pkg) { UsageInsights.label(context, pkg) }
    val times = remember(pkg) { limits.extensionsToday(pkg) }
    val step = remember(times) { Ladder.step(times) }
    var asking by remember(pkg) { mutableStateOf(startAsking) }
    BackHandler(onBack = onClose)

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
    ) {
        SkyScene(rememberSkyPhase(), c.background, Modifier.fillMaxWidth().height(230.dp))
        Column(Modifier.padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("That's your $name time for today", style = MaterialTheme.typography.headlineSmall, color = c.text)
            val chose = limits.minutes[pkg] ?: 0
            val extra = limits.extraMinutesToday(pkg)
            Text(
                buildString {
                    append("You gave $name ${minutesText(chose)} a day")
                    if (extra > 0) append(", plus ${minutesText(extra)} extra today")
                    append(". It starts fresh tomorrow.")
                },
                style = MaterialTheme.typography.bodyLarge,
                color = c.subtext,
            )
            val instead = remember { Answers.get(context).list(Q.INSTEAD).randomOrNull() }
            if (instead != null) Text("Maybe now: ${instead.lowercase()}.", style = MaterialTheme.typography.bodyLarge, color = c.text)
            Spacer(Modifier.height(4.dp))
            AccentButton("Close $name", onClose, Modifier.fillMaxWidth())
            if (!asking) {
                TextButton(onClick = { asking = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("I need more time", color = c.subtext, style = MaterialTheme.typography.labelLarge)
                }
            }
            AnimatedVisibility(asking, enter = fadeIn(tween(400)) + expandVertically(tween(400))) {
                MoreTime(pkg, name, step, onMore)
            }
            Text(
                "Calls, messages and settings always stay open.",
                style = MaterialTheme.typography.bodySmall,
                color = c.subtext,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun MoreTime(pkg: String, name: String, step: Ladder, onMore: (Int, String?) -> Unit) {
    val context = LocalContext.current
    val c = Stratas.colors
    var left by remember(step) { mutableIntStateOf(step.waitSeconds) }
    LaunchedEffect(step) { while (left > 0) { delay(1_000); left-- } }
    var why by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    val sentence = remember(name) { "I'm choosing more $name over my ${partOfDay()}" }

    StratasCard {
        SectionLabel(
            when {
                step.breathe -> "First, one slow breath"
                step.sentence -> "One more step"
                step.showTotals -> "Your day so far"
                else -> "Why keep going?"
            },
            Icons.Outlined.Spa,
        )
        Spacer(Modifier.height(14.dp))

        if (step.breathe) {
            Breath(done = left == 0)
        }
        if (step.showTotals) {
            val totals by androidx.compose.runtime.produceState<Pair<Long, Long>?>(null, pkg) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    val all = Limits.usedTodayAll(context)
                    (all[pkg] ?: 0L) to Limits.appTimeToday(context, all)
                }
            }
            totals?.let { (app, phone) ->
                Text("$name today: ${duration(app)}", style = MaterialTheme.typography.titleMedium, color = c.text)
                Spacer(Modifier.height(4.dp))
                val goal = Answers.get(context).float(Q.SCREEN_GOAL)
                Text(
                    "All your apps today: ${duration(phone)}" + (goal?.let { ". Your goal is ${hoursText(it)} a day." } ?: "."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.subtext,
                )
                Spacer(Modifier.height(14.dp))
            }
        }
        if (step.askWhy) {
            Text("Type what you want to do in $name. Saying it often makes it clearer.", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
            Spacer(Modifier.height(10.dp))
            Field(why, { why = it }, "I want to…")
            Spacer(Modifier.height(14.dp))
        }
        if (step.sentence) {
            Text("Type this sentence to keep going:", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
            Spacer(Modifier.height(6.dp))
            Text("“$sentence”", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            Field(typed, { typed = it }, "Type it here")
            Spacer(Modifier.height(14.dp))
        }

        val ready = left == 0 &&
            (!step.askWhy || why.trim().length >= 4) &&
            (!step.sentence || same(typed, sentence))
        if (left > 0) {
            LinearProgressIndicator(
                progress = { 1f - left / step.waitSeconds.toFloat() },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                color = c.accent,
                trackColor = c.chip,
            )
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = { onMore(step.minutes, why.takeIf { step.askWhy }) },
            enabled = ready,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(23.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = c.chip, contentColor = c.text,
                disabledContainerColor = c.chip.copy(alpha = 0.5f), disabledContentColor = c.subtext,
            ),
            elevation = null,
        ) {
            Text(
                if (left > 0) "Wait ${left / 60}:${"%02d".format(left % 60)}" else "Add ${step.minutes} more minutes",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** A circle that grows as you breathe in and shrinks as you breathe out, four seconds each way. */
@Composable
private fun Breath(done: Boolean) {
    val c = Stratas.colors
    var inhale by remember { mutableStateOf(true) }
    val s = remember { Animatable(0.55f) }
    LaunchedEffect(Unit) {
        while (true) {
            inhale = true
            s.animateTo(1f, tween(4_000, easing = FastOutSlowInEasing))
            inhale = false
            s.animateTo(0.55f, tween(4_000, easing = FastOutSlowInEasing))
        }
    }
    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(140.dp).scale(s.value).clip(CircleShape).background(c.gold.copy(alpha = 0.22f)))
        Box(Modifier.size(84.dp).scale(s.value).clip(CircleShape).background(c.gold.copy(alpha = 0.9f)))
    }
    Text(
        when {
            done -> "Still want it? It's yours."
            inhale -> "Breathe in…"
            else -> "Breathe out…"
        },
        style = MaterialTheme.typography.bodyLarge,
        color = c.text,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, placeholder: String) {
    val c = Stratas.colors
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = c.subtext) },
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.chip, cursorColor = c.accent,
            focusedContainerColor = c.chip.copy(alpha = 0.35f), unfocusedContainerColor = c.chip.copy(alpha = 0.35f),
        ),
    )
}

/** Same words, ignoring capitals, extra spaces, curly quotes and a final full stop. */
private fun same(a: String, b: String): Boolean {
    fun norm(s: String) = s.lowercase().replace('’', '\'').replace(Regex("\\s+"), " ").trim().trimEnd('.', '!')
    return norm(a) == norm(b)
}

private fun partOfDay(): String = when (LocalTime.now().hour) {
    in 5..11 -> "morning"
    in 12..16 -> "afternoon"
    in 17..21 -> "evening"
    else -> "night"
}
