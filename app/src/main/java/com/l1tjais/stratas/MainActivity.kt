package com.l1tjais.stratas

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.l1tjais.stratas.ui.home.MainShell
import com.l1tjais.stratas.ui.home.ShellActions
import com.l1tjais.stratas.ui.home.accent
import com.l1tjais.stratas.ui.home.SkySize
import com.l1tjais.stratas.ui.home.sky
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.ui.StratasTheme
import com.l1tjais.stratas.ui.UpdateDialog
import com.l1tjais.stratas.ui.rememberSkyPhase
import com.l1tjais.stratas.ui.WhatsNewDialog
import com.l1tjais.stratas.update.Release
import com.l1tjais.stratas.update.UpdateState
import com.l1tjais.stratas.update.Updater
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveable
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.AppJournal
import com.l1tjais.stratas.ui.InsightsScreen
import com.l1tjais.stratas.ui.IntroScreen
import com.l1tjais.stratas.ui.setup.SetupScreen

/** The screens of the app. */
enum class Screen(val label: String) { Intro("Intro"), Setup("Setup"), Home("Home"), Insights("What I've learned") }

class MainActivity : ComponentActivity() {
    /** True while the sunrise plays on opening the app. */
    private var sunrise by mutableStateOf(false)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val notes = assets.open("whats_new.md").bufferedReader().use { it.readText() }
        val showAfterUpdate = shouldShowWhatsNew()

        setContent {
            val answers = remember { Answers.get(applicationContext) }
            val dark = when (answers[Q.THEME]) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val phase = rememberSkyPhase()
            // First open: the sunrise intro, then setup. After that, straight home.
            var screen by rememberSaveable {
                mutableStateOf(
                    when {
                        answers.setupDone -> Screen.Home
                        answers[Q.INTRO_SEEN] == null -> Screen.Intro
                        else -> Screen.Setup
                    },
                )
            }
            // The sunrise belongs to opening Stratas on its main screen. Coming back to setup (changing
            // answers) or another screen drops it, so it doesn't play later when you close that screen.
            if (sunrise && screen != Screen.Home) androidx.compose.runtime.SideEffect { sunrise = false }
            // The main screen notes its own tabs.
            LaunchedEffect(screen) { if (screen != Screen.Setup && screen != Screen.Home) AppJournal.onScreen(screen.label) }
            // The sky sits behind the status bar, so its icons follow the sky: dark on a pale sky, light otherwise.
            // With the sky turned off, they follow dark or light instead.
            val board = remember { Board.get(applicationContext) }
            val skyOff = board.sky() == SkySize.Off && screen == Screen.Home
            val scrolledTop = com.l1tjais.stratas.ui.home.TopBar.pale.takeIf { screen == Screen.Home && !sunrise }
            LaunchedEffect(phase, dark, sunrise, skyOff, scrolledTop) {
                val clear = android.graphics.Color.TRANSPARENT
                val paleTop = scrolledTop ?: if (skyOff) !dark else phase.isBright && !sunrise
                enableEdgeToEdge(
                    statusBarStyle = if (paleTop) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
                )
            }
            StratasTheme(dark, board.accent()?.let { if (dark) it.dark else it.light }) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val state by Updater.state.collectAsStateWithLifecycle()
                    var showNotes by remember { mutableStateOf(showAfterUpdate) }
                    // The reminder pops up once per app open; "Later" hides it until next time.
                    var dismissedFor by remember { mutableStateOf<Int?>(null) }
                    val available = (state as? UpdateState.Available)?.release
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(350)) },
                        label = "screen",
                    ) { s ->
                        when (s) {
                            Screen.Intro -> IntroScreen(onBegin = {
                                answers[Q.INTRO_SEEN] = "yes"
                                screen = Screen.Setup
                            })
                            Screen.Setup -> SetupScreen(
                                answers = answers,
                                onFinish = { screen = Screen.Home },
                                onClose = if (answers.setupDone) ({ screen = Screen.Home }) else null,
                            )
                            Screen.Home -> MainShell(
                                updateState = state,
                                actions = ShellActions(
                                    onCheckForUpdates = { checkForUpdates() },
                                    onUpdate = { available?.let { install(it) } },
                                    onAllowInstalls = { Updater.openInstallPermissionSettings(this@MainActivity) },
                                    onShowWhatsNew = { showNotes = true },
                                    onEditAnswers = { screen = Screen.Setup },
                                ),
                                phase = phase,
                            )
                            Screen.Insights -> InsightsScreen(onBack = { screen = Screen.Home })
                        }
                    }
                    // Every time you open Stratas, the sunrise plays over Today, then fades away.
                    AnimatedVisibility(
                        visible = sunrise && screen == Screen.Home,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(600)),
                    ) {
                        IntroScreen(onBegin = { sunrise = false }, welcomeBack = welcomeLine(answers.name))
                    }
                    val onHome = screen == Screen.Home && !sunrise
                    if (showNotes && onHome) WhatsNewDialog(notes) { showNotes = false }
                    if (onHome && available != null && !showNotes && dismissedFor != available.versionCode) {
                        UpdateDialog(
                            release = available,
                            onUpdate = { dismissedFor = available.versionCode; install(available) },
                            onLater = { dismissedFor = available.versionCode },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppJournal.opened()
        // Play the sunrise when you open the app, but not when coming back from a screen Stratas
        // opened itself (settings, the installer), after turning or folding the phone, or after a blink away.
        val awayLong = stoppedAt == 0L || System.currentTimeMillis() - stoppedAt > 3_000
        if (!Away.ownTrip && !keepScreenOnRecreate && awayLong && Answers.get(applicationContext).setupDone) sunrise = true
        Away.ownTrip = false
        keepScreenOnRecreate = false
    }

    override fun onStop() {
        super.onStop()
        AppJournal.closed(applicationContext)
        stoppedAt = System.currentTimeMillis()
        if (isChangingConfigurations) keepScreenOnRecreate = true
    }

    private fun welcomeLine(name: String?): String {
        val hello = when (java.time.LocalTime.now().hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            in 18..22 -> "Good evening"
            else -> "Hey, it's late"
        }
        return if (name != null) "$hello, $name." else "$hello."
    }

    companion object {
        /** Set while the screen is being rebuilt after turning or folding the phone. */
        private var keepScreenOnRecreate = false
    }

    override fun onResume() {
        super.onResume()
        // Every time the app opens (or you come back from the "allow updates" screen), look for a new version.
        when (val s = Updater.state.value) {
            is UpdateState.Downloading, is UpdateState.Installing -> Unit
            // Back from the "allow updates" screen: carry on with the update.
            is UpdateState.NeedsPermission ->
                if (packageManager.canRequestPackageInstalls()) install(s.release) else checkForUpdates()
            else -> checkForUpdates()
        }
    }

    private fun checkForUpdates() {
        lifecycleScope.launch { Updater.check(applicationContext) }
    }

    private fun install(release: Release) {
        lifecycleScope.launch { Updater.installUpdate(applicationContext, release) }
    }

    /** True right after an update, so you see what changed. Not on the very first install. */
    private fun shouldShowWhatsNew(): Boolean {
        val prefs = getSharedPreferences("app", Context.MODE_PRIVATE)
        val lastSeen = prefs.getInt("last_seen_version", 0)
        prefs.edit().putInt("last_seen_version", BuildConfig.VERSION_CODE).apply()
        return lastSeen in 1 until BuildConfig.VERSION_CODE
    }
}
